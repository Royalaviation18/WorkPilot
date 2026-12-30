package com.workpilot.knowledge.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.api.dto.DocumentResponse;
import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.document.storage.ObjectStorageClient;
import com.workpilot.knowledge.ai.EmbeddingClient;
import com.workpilot.knowledge.repository.DocumentChunkRecord;
import com.workpilot.knowledge.repository.KnowledgeChunkStore;
import com.workpilot.knowledge.service.TextChunker.TextChunk;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Orchestrates background document text extraction, chunking, optional vector embedding, and persistence.
 */
@Service
public class KnowledgeIngestionService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeIngestionService.class);
    private static final int MAX_ERROR_LENGTH = 500;

    private final DocumentRepository documentRepository;
    private final WorkspaceAccessService workspaceAccessService;
    private final ObjectStorageClient objectStorageClient;
    private final DocumentTextExtractor textExtractor;
    private final TextChunker textChunker;
    private final EmbeddingClient embeddingClient;
    private final KnowledgeChunkStore chunkStore;
    private final TransactionTemplate transactionTemplate;
    private final Executor ingestionTaskExecutor;

    public KnowledgeIngestionService(
            DocumentRepository documentRepository,
            WorkspaceAccessService workspaceAccessService,
            ObjectStorageClient objectStorageClient,
            DocumentTextExtractor textExtractor,
            TextChunker textChunker,
            EmbeddingClient embeddingClient,
            KnowledgeChunkStore chunkStore,
            PlatformTransactionManager transactionManager,
            @Qualifier("ingestionTaskExecutor") Executor ingestionTaskExecutor
    ) {
        this.documentRepository = documentRepository;
        this.workspaceAccessService = workspaceAccessService;
        this.objectStorageClient = objectStorageClient;
        this.textExtractor = textExtractor;
        this.textChunker = textChunker;
        this.embeddingClient = embeddingClient;
        this.chunkStore = chunkStore;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.ingestionTaskExecutor = ingestionTaskExecutor;
    }

    public DocumentResponse triggerReindex(UUID workspaceId, UUID documentId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.MEMBER);

        Document updated = transactionTemplate.execute(status -> {
            Document doc = documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)
                    .orElseThrow(() -> ApiException.notFound("Document not found"));

            boolean recentlyProcessing = doc.getStatus() == DocumentStatus.PROCESSING
                    && doc.getUpdatedAt() != null
                    && doc.getUpdatedAt().isAfter(Instant.now().minus(2, ChronoUnit.MINUTES));
            if (recentlyProcessing) {
                throw new ApiException(HttpStatus.CONFLICT, "Document ingestion is already in progress");
            }

            doc.markProcessing();
            return documentRepository.save(doc);
        });

        ingestionTaskExecutor.execute(() -> ingestDocument(workspaceId, documentId));
        return DocumentResponse.from(updated);
    }

    public void ingestDocument(UUID workspaceId, UUID documentId) {
        DocumentSnapshot snapshot = markProcessingAndSnapshot(workspaceId, documentId);
        if (snapshot == null) {
            return;
        }

        try {
            byte[] bytes = objectStorageClient.download(snapshot.storageBucket(), snapshot.storageKey());
            String text = textExtractor.extract(snapshot.originalFilename(), snapshot.contentType(), bytes);
            List<TextChunk> textChunks = textChunker.chunk(text);
            if (textChunks.isEmpty()) {
                throw new IllegalStateException("Document produced zero searchable chunks");
            }

            List<float[]> vectors = generateEmbeddings(textChunks);
            List<DocumentChunkRecord> records = buildChunkRecords(workspaceId, documentId, textChunks, vectors);

            Boolean saved = transactionTemplate.execute(status -> {
                Document current = documentRepository.findByIdAndWorkspaceId(documentId, workspaceId).orElse(null);
                if (current == null) {
                    log.info("Skipping chunk save because document={} was deleted during ingestion", documentId);
                    return Boolean.FALSE;
                }
                chunkStore.replaceDocumentChunks(documentId, records);
                current.markIndexed();
                documentRepository.save(current);
                return Boolean.TRUE;
            });

            if (Boolean.TRUE.equals(saved)) {
                log.info("Indexed document={} workspace={} chunks={} embedded={}",
                        documentId, workspaceId, records.size(), !vectors.isEmpty());
            }
        } catch (RuntimeException ex) {
            log.warn("Document ingestion failed document={} workspace={}: {}",
                    documentId, workspaceId, ex.getMessage(), ex);
            markFailedSafely(workspaceId, documentId, ex.getMessage());
        }
    }

    private DocumentSnapshot markProcessingAndSnapshot(UUID workspaceId, UUID documentId) {
        return transactionTemplate.execute(status -> {
            Document doc = documentRepository.findByIdAndWorkspaceId(documentId, workspaceId).orElse(null);
            if (doc == null) {
                log.info("Document={} not found for ingestion (likely deleted)", documentId);
                return null;
            }
            doc.markProcessing();
            doc = documentRepository.save(doc);
            return new DocumentSnapshot(
                    doc.getOriginalFilename(),
                    doc.getContentType(),
                    doc.getStorageBucket(),
                    doc.getStorageKey()
            );
        });
    }

    private List<float[]> generateEmbeddings(List<TextChunk> textChunks) {
        if (!embeddingClient.isEnabled()) {
            return List.of();
        }
        List<String> contents = textChunks.stream().map(TextChunk::content).toList();
        List<float[]> vectors = embeddingClient.embedBatch(contents);
        if (vectors == null || vectors.size() != textChunks.size()) {
            throw new IllegalStateException("Embedding provider returned mismatched vector count");
        }
        return vectors;
    }

    private static List<DocumentChunkRecord> buildChunkRecords(
            UUID workspaceId,
            UUID documentId,
            List<TextChunk> chunks,
            List<float[]> vectors
    ) {
        List<DocumentChunkRecord> records = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            TextChunk chunk = chunks.get(i);
            float[] vector = i < vectors.size() ? vectors.get(i) : null;
            records.add(new DocumentChunkRecord(
                    UUID.randomUUID(),
                    workspaceId,
                    documentId,
                    chunk.chunkIndex(),
                    chunk.content(),
                    chunk.tokenEstimate(),
                    vector
            ));
        }
        return records;
    }

    private void markFailedSafely(UUID workspaceId, UUID documentId, String message) {
        String truncated = (message == null || message.isBlank())
                ? "Document ingestion failed"
                : (message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message);

        try {
            transactionTemplate.executeWithoutResult(status ->
                    documentRepository.findByIdAndWorkspaceId(documentId, workspaceId).ifPresent(doc -> {
                        doc.markFailed(truncated);
                        documentRepository.save(doc);
                    })
            );
        } catch (RuntimeException persistenceEx) {
            log.error("Failed to persist FAILED state for document={}", documentId, persistenceEx);
        }
    }

    private record DocumentSnapshot(
            String originalFilename,
            String contentType,
            String storageBucket,
            String storageKey
    ) {
    }
}
