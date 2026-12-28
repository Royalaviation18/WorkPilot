package com.workpilot.document.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.config.StorageProperties;
import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.document.storage.ObjectStorageClient;
import com.workpilot.events.DocumentUploadedEvent;
import com.workpilot.workspace.domain.Workspace;
import com.workpilot.workspace.domain.WorkspaceMember;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private WorkspaceAccessService workspaceAccessService;

    @Mock
    private ObjectStorageClient objectStorageClient;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private DocumentService documentService;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties(
                "http://localhost:9000",
                "us-east-1",
                "workpilot",
                "workpilot_dev_password",
                "workpilot-documents",
                true
        );
        documentService = new DocumentService(
                documentRepository,
                workspaceAccessService,
                objectStorageClient,
                properties,
                eventPublisher
        );
    }

    @Test
    void uploadSanitizesFilenameUploadsToStorageSavesMetadataAndPublishesEvent() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        byte[] content = "# WorkPilot Spec\nHello".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../../specs/architecture notes.md",
                "application/octet-stream",
                content
        );

        when(documentRepository.save(any(Document.class))).thenAnswer(invocation -> {
            Document doc = invocation.getArgument(0);
            ReflectionTestUtils.setField(doc, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(doc, "createdAt", Instant.now());
            ReflectionTestUtils.setField(doc, "updatedAt", Instant.now());
            return doc;
        });

        DocumentResponse response = documentService.upload(workspaceId, userId, file);

        verify(workspaceAccessService).requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);
        verify(objectStorageClient).upload(
                eq("workpilot-documents"),
                org.mockito.ArgumentMatchers.contains("architecture_notes.md"),
                eq(content),
                eq("text/markdown")
        );
        assertThat(response.originalFilename()).isEqualTo("architecture_notes.md");
        assertThat(response.contentType()).isEqualTo("text/markdown");
        assertThat(response.sizeBytes()).isEqualTo(content.length);
        assertThat(response.checksumSha256()).hasSize(64);
        assertThat(response.status()).isEqualTo(DocumentStatus.UPLOADED);

        ArgumentCaptor<DocumentUploadedEvent> eventCaptor = ArgumentCaptor.forClass(DocumentUploadedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().documentId()).isEqualTo(response.id());
        assertThat(eventCaptor.getValue().metadata().workspaceId()).isEqualTo(workspaceId);
    }

    @Test
    void uploadRejectsUnsupportedExtension() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "malware.exe",
                "application/octet-stream",
                "binary".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> documentService.upload(workspaceId, userId, file))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void uploadCleansUpObjectIfMetadataPersistenceFails() {
        UUID workspaceId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "notes.txt",
                "text/plain",
                "hello".getBytes(StandardCharsets.UTF_8)
        );

        doThrow(new RuntimeException("DB down")).when(documentRepository).save(any(Document.class));

        assertThatThrownBy(() -> documentService.upload(workspaceId, userId, file))
                .isInstanceOf(RuntimeException.class);

        verify(objectStorageClient).delete(eq("workpilot-documents"), any());
    }

    @Test
    void deleteBlocksNonAdminWhoDidNotUploadDocument() {
        UUID workspaceId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID uploaderId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();

        Workspace workspace = new Workspace("Eng", "eng", uploaderId);
        WorkspaceMember member = new WorkspaceMember(workspace, actorId, WorkspaceRole.MEMBER);
        Document doc = new Document(
                workspaceId, uploaderId, "notes.txt", "text/plain", 5L,
                "a".repeat(64), "workpilot-documents", "key"
        );

        when(workspaceAccessService.requireAccess(workspaceId, actorId, WorkspaceRole.MEMBER)).thenReturn(member);
        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> documentService.deleteDocument(workspaceId, documentId, actorId))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void deleteAllowsUploaderToDeleteOwnDocument() {
        UUID workspaceId = UUID.randomUUID();
        UUID uploaderId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();

        Workspace workspace = new Workspace("Eng", "eng", uploaderId);
        WorkspaceMember member = new WorkspaceMember(workspace, uploaderId, WorkspaceRole.MEMBER);
        Document doc = new Document(
                workspaceId, uploaderId, "notes.txt", "text/plain", 5L,
                "a".repeat(64), "workpilot-documents", "key-1"
        );

        when(workspaceAccessService.requireAccess(workspaceId, uploaderId, WorkspaceRole.MEMBER)).thenReturn(member);
        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));

        documentService.deleteDocument(workspaceId, documentId, uploaderId);

        verify(documentRepository).delete(doc);
        verify(objectStorageClient).delete("workpilot-documents", "key-1");
    }
}
