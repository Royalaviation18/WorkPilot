package com.workpilot.document.api;

import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.service.DocumentService;
import com.workpilot.document.service.DocumentService.DownloadedDocument;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Workspace-scoped REST endpoints for uploading, listing, downloading, and deleting documents.
 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @RequestParam("file") MultipartFile file
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.upload(workspaceId, userId, file));
    }

    @GetMapping
    public ResponseEntity<List<DocumentResponse>> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(documentService.listDocuments(workspaceId, userId));
    }

    @GetMapping("/{documentId}")
    public ResponseEntity<DocumentResponse> get(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID documentId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(documentService.getDocument(workspaceId, documentId, userId));
    }

    @GetMapping("/{documentId}/download")
    public ResponseEntity<byte[]> download(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID documentId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        DownloadedDocument downloaded = documentService.downloadDocument(workspaceId, documentId, userId);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(downloaded.contentType()));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(downloaded.filename()).build()
        );
        return ResponseEntity.ok().headers(headers).body(downloaded.content());
    }

    @DeleteMapping("/{documentId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID workspaceId,
            @PathVariable UUID documentId
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        documentService.deleteDocument(workspaceId, documentId, userId);
        return ResponseEntity.noContent().build();
    }
}
