package com.workpilot.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.document.storage.ObjectStorageClient;
import com.workpilot.knowledge.ai.EmbeddingClient;
import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.repository.KnowledgeChunkStore;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

@ExtendWith(MockitoExtension.class)
class KnowledgeIngestionServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private WorkspaceAccessService workspaceAccessService;

    @Mock
    private ObjectStorageClient objectStorageClient;

    @Mock
    private EmbeddingClient embeddingClient;

    @Mock
    private KnowledgeChunkStore chunkStore;

    private KnowledgeIngestionService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        Executor directExecutor = Runnable::run;

        service = new KnowledgeIngestionService(
                documentRepository,
                workspaceAccessService,
                objectStorageClient,
                new DocumentTextExtractor(),
                new TextChunker(new KnowledgeProperties(900, 150, 8, null, null)),
                embeddingClient,
                chunkStore,
                txManager,
                directExecutor
        );
    }

    @Test
    void ingestDocumentExtractsChunksStoresThemAndMarksIndexed() {
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        Document doc = new Document(
                workspaceId,
                UUID.randomUUID(),
                "architecture.md",
                "text/markdown",
                42L,
                "a".repeat(64),
                "workpilot-documents",
                "workspaces/" + workspaceId + "/documents/" + documentId + "/architecture.md"
        );
        ReflectionTestUtils.setField(doc, "id", documentId);

        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));
        when(objectStorageClient.download(doc.getStorageBucket(), doc.getStorageKey()))
                .thenReturn("WorkPilot uses modular monolith architecture.".getBytes(StandardCharsets.UTF_8));
        when(embeddingClient.isEnabled()).thenReturn(false);

        service.ingestDocument(workspaceId, documentId);

        assertThat(doc.getStatus()).isEqualTo(DocumentStatus.INDEXED);
        assertThat(doc.getErrorMessage()).isNull();
        verify(chunkStore).replaceDocumentChunks(eq(documentId), any(List.class));
    }

    @Test
    void ingestDocumentMarksFailedWhenFileCannotBeExtracted() {
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        Document doc = new Document(
                workspaceId,
                UUID.randomUUID(),
                "empty.txt",
                "text/plain",
                0L,
                "b".repeat(64),
                "workpilot-documents",
                "workspaces/" + workspaceId + "/documents/" + documentId + "/empty.txt"
        );
        ReflectionTestUtils.setField(doc, "id", documentId);

        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));
        when(objectStorageClient.download(doc.getStorageBucket(), doc.getStorageKey()))
                .thenReturn("   ".getBytes(StandardCharsets.UTF_8));

        service.ingestDocument(workspaceId, documentId);

        assertThat(doc.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(doc.getErrorMessage()).contains("No extractable text");
        verify(chunkStore, never()).replaceDocumentChunks(any(), any());
    }

    @Test
    void triggerReindexRejectsWhenRecentlyProcessing() {
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Document doc = new Document(
                workspaceId,
                userId,
                "notes.txt",
                "text/plain",
                10L,
                "c".repeat(64),
                "workpilot-documents",
                "key"
        );
        ReflectionTestUtils.setField(doc, "id", documentId);
        ReflectionTestUtils.setField(doc, "updatedAt", java.time.Instant.now());
        doc.markProcessing();

        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.triggerReindex(workspaceId, documentId, userId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already in progress");

        verify(workspaceAccessService).requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);
    }

    @Test
    void triggerReindexExecutesIngestionForFailedDocument() {
        UUID workspaceId = UUID.randomUUID();
        UUID documentId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Document doc = new Document(
                workspaceId,
                userId,
                "notes.txt",
                "text/plain",
                25L,
                "d".repeat(64),
                "workpilot-documents",
                "key"
        );
        ReflectionTestUtils.setField(doc, "id", documentId);
        doc.markFailed("temporary failure");

        when(documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)).thenReturn(Optional.of(doc));
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));
        when(objectStorageClient.download("workpilot-documents", "key"))
                .thenReturn("Retry succeeded cleanly.".getBytes(StandardCharsets.UTF_8));
        when(embeddingClient.isEnabled()).thenReturn(false);

        DocumentResponse response = service.triggerReindex(workspaceId, documentId, userId);

        assertThat(response.id()).isEqualTo(documentId);
        assertThat(doc.getStatus()).isEqualTo(DocumentStatus.INDEXED);
    }
}
