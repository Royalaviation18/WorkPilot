package com.workpilot.document.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.config.StorageProperties;
import com.workpilot.document.domain.Document;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.document.storage.ObjectStorageClient;
import com.workpilot.events.DocumentUploadedEvent;
import com.workpilot.events.EventMetadata;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.io.IOException;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Handles workspace-scoped document uploads, metadata queries, downloads, and deletion.
 */
@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "txt", "md", "markdown", "csv", "json", "doc", "docx"
    );

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "text/plain",
            "text/markdown",
            "text/csv",
            "application/json",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private final DocumentRepository documentRepository;
    private final WorkspaceAccessService workspaceAccessService;
    private final ObjectStorageClient objectStorageClient;
    private final StorageProperties storageProperties;
    private final ApplicationEventPublisher eventPublisher;

    public DocumentService(
            DocumentRepository documentRepository,
            WorkspaceAccessService workspaceAccessService,
            ObjectStorageClient objectStorageClient,
            StorageProperties storageProperties,
            ApplicationEventPublisher eventPublisher
    ) {
        this.documentRepository = documentRepository;
        this.workspaceAccessService = workspaceAccessService;
        this.objectStorageClient = objectStorageClient;
        this.storageProperties = storageProperties;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public DocumentResponse upload(UUID workspaceId, UUID userId, MultipartFile file) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);

        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Uploaded file must not be empty");
        }

        String sanitizedFilename = sanitizeFilename(file.getOriginalFilename());
        String contentType = resolveAndValidateContentType(file.getContentType(), sanitizedFilename);
        byte[] bytes = readBytes(file);
        String checksum = sha256Hex(bytes);

        String bucket = storageProperties.bucket();
        String storageKey = "workspaces/" + workspaceId + "/documents/" + UUID.randomUUID() + "/" + sanitizedFilename;

        objectStorageClient.upload(bucket, storageKey, bytes, contentType);

        Document document = new Document(
                workspaceId,
                userId,
                sanitizedFilename,
                contentType,
                bytes.length,
                checksum,
                bucket,
                storageKey
        );

        try {
            document = documentRepository.save(document);
        } catch (RuntimeException ex) {
            cleanupOrphanObject(bucket, storageKey);
            throw ex;
        }

        eventPublisher.publishEvent(new DocumentUploadedEvent(
                EventMetadata.of("DocumentUploaded", "1.0", workspaceId, UUID.randomUUID().toString()),
                document.getId(),
                userId,
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getStorageBucket(),
                document.getStorageKey(),
                document.getChecksumSha256()
        ));

        return DocumentResponse.from(document);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> listDocuments(UUID workspaceId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        return documentRepository.findAllByWorkspaceIdOrderByCreatedAtDesc(workspaceId).stream()
                .map(DocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocument(UUID workspaceId, UUID documentId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        Document document = findDocumentInWorkspace(workspaceId, documentId);
        return DocumentResponse.from(document);
    }

    @Transactional(readOnly = true)
    public DownloadedDocument downloadDocument(UUID workspaceId, UUID documentId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);
        Document document = findDocumentInWorkspace(workspaceId, documentId);
        byte[] content = objectStorageClient.download(document.getStorageBucket(), document.getStorageKey());
        return new DownloadedDocument(
                document.getOriginalFilename(),
                document.getContentType(),
                content
        );
    }

    @Transactional
    public void deleteDocument(UUID workspaceId, UUID documentId, UUID userId) {
        WorkspaceMember actor = workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);
        Document document = findDocumentInWorkspace(workspaceId, documentId);

        boolean canDelete = actor.getRole().hasAtLeast(WorkspaceRole.ADMIN)
                || document.getUploadedBy().equals(userId);
        if (!canDelete) {
            throw ApiException.forbidden("Only workspace admins or the uploader can delete this document");
        }

        documentRepository.delete(document);
        objectStorageClient.delete(document.getStorageBucket(), document.getStorageKey());
    }

    private Document findDocumentInWorkspace(UUID workspaceId, UUID documentId) {
        return documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));
    }

    private void cleanupOrphanObject(String bucket, String storageKey) {
        try {
            objectStorageClient.delete(bucket, storageKey);
        } catch (RuntimeException cleanupEx) {
            log.warn("Failed to clean up orphan object bucket={} key={}", bucket, storageKey, cleanupEx);
        }
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("Unable to read uploaded file content");
        }
    }

    private static String sanitizeFilename(String rawFilename) {
        if (rawFilename == null || rawFilename.isBlank()) {
            return "untitled";
        }
        String baseName = Paths.get(rawFilename.replace('\\', '/')).getFileName().toString();
        String cleaned = baseName.replaceAll("[^a-zA-Z0-9._-]", "_").replaceAll("\\.{2,}", ".");
        if (cleaned.isBlank() || cleaned.equals(".")) {
            return "untitled";
        }
        return cleaned.length() > 255 ? cleaned.substring(0, 255) : cleaned;
    }

    private static String resolveAndValidateContentType(String rawContentType, String filename) {
        String normalizedType = rawContentType == null
                ? ""
                : rawContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        String extension = extractExtension(filename);

        boolean allowedByMime = ALLOWED_CONTENT_TYPES.contains(normalizedType);
        boolean allowedByExtension = ALLOWED_EXTENSIONS.contains(extension);

        if (allowedByMime) {
            return normalizedType;
        }
        if ((normalizedType.isBlank() || "application/octet-stream".equals(normalizedType)) && allowedByExtension) {
            return inferContentType(extension);
        }

        throw ApiException.badRequest(
                "Unsupported file type. Allowed extensions: " + String.join(", ", ALLOWED_EXTENSIONS)
        );
    }

    private static String extractExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }

    private static String inferContentType(String extension) {
        return switch (extension) {
            case "pdf" -> "application/pdf";
            case "md", "markdown" -> "text/markdown";
            case "csv" -> "text/csv";
            case "json" -> "application/json";
            case "doc" -> "application/msword";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            default -> "text/plain";
        };
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    /**
     * Binary payload and metadata returned for document downloads.
     */
    public record DownloadedDocument(String filename, String contentType, byte[] content) {
    }
}
