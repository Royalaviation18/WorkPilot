package com.workpilot.knowledge.service;

import com.workpilot.common.exception.ApiException;
import com.workpilot.document.domain.Document;
import com.workpilot.document.domain.DocumentStatus;
import com.workpilot.document.repository.DocumentRepository;
import com.workpilot.knowledge.ai.AnswerSynthesisClient;
import com.workpilot.knowledge.ai.EmbeddingClient;
import com.workpilot.knowledge.api.dto.DocumentPreviewResponse;
import com.workpilot.knowledge.api.dto.DocumentPreviewResponse.ChunkPreview;
import com.workpilot.knowledge.api.dto.KnowledgeAskResponse;
import com.workpilot.knowledge.api.dto.KnowledgeSearchResponse;
import com.workpilot.knowledge.api.dto.KnowledgeStatsResponse;
import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.repository.KnowledgeChunkStore;
import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import com.workpilot.workspace.domain.WorkspaceRole;
import com.workpilot.workspace.service.WorkspaceAccessService;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides workspace-isolated knowledge search, stats, and grounded Q&amp;A over indexed documents.
 */
@Service
public class KnowledgeQueryService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeQueryService.class);
    private static final int MAX_SEARCH_LIMIT = 20;

    private final WorkspaceAccessService workspaceAccessService;
    private final DocumentRepository documentRepository;
    private final KnowledgeChunkStore chunkStore;
    private final EmbeddingClient embeddingClient;
    private final AnswerSynthesisClient answerSynthesisClient;
    private final KnowledgeProperties properties;

    public KnowledgeQueryService(
            WorkspaceAccessService workspaceAccessService,
            DocumentRepository documentRepository,
            KnowledgeChunkStore chunkStore,
            EmbeddingClient embeddingClient,
            AnswerSynthesisClient answerSynthesisClient,
            KnowledgeProperties properties
    ) {
        this.workspaceAccessService = workspaceAccessService;
        this.documentRepository = documentRepository;
        this.chunkStore = chunkStore;
        this.embeddingClient = embeddingClient;
        this.answerSynthesisClient = answerSynthesisClient;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public KnowledgeSearchResponse search(UUID workspaceId, UUID userId, String rawQuery, Integer requestedLimit) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        String query = validateQuery(rawQuery);
        int limit = resolveLimit(requestedLimit);

        List<KnowledgeSearchHit> hits;
        String searchMode;

        if (embeddingClient.isEnabled()) {
            try {
                float[] queryVector = embeddingClient.embed(query);
                hits = chunkStore.searchHybrid(workspaceId, query, queryVector, limit);
                searchMode = "HYBRID_PGVECTOR";
            } catch (RuntimeException ex) {
                log.warn("Embedding query failed; falling back to full-text search: {}", ex.getMessage());
                hits = chunkStore.searchFullText(workspaceId, query, limit);
                searchMode = "FULL_TEXT_FALLBACK";
            }
        } else {
            hits = chunkStore.searchFullText(workspaceId, query, limit);
            searchMode = "FULL_TEXT";
        }

        return new KnowledgeSearchResponse(query, searchMode, hits.size(), hits);
    }

    @Transactional(readOnly = true)
    public KnowledgeAskResponse ask(UUID workspaceId, UUID userId, String rawQuestion, Integer requestedLimit) {
        KnowledgeSearchResponse searchResult = search(workspaceId, userId, rawQuestion, requestedLimit);
        String answer = answerSynthesisClient.synthesize(searchResult.query(), searchResult.hits());
        return new KnowledgeAskResponse(
                searchResult.query(),
                answer,
                answerSynthesisClient.isEnabled() && !searchResult.hits().isEmpty(),
                answerSynthesisClient.providerName(),
                searchResult.searchMode(),
                searchResult.hits()
        );
    }

    @Transactional(readOnly = true)
    public KnowledgeStatsResponse getStats(UUID workspaceId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        long totalDocs = documentRepository.countByWorkspaceId(workspaceId);
        long indexedDocs = documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.INDEXED);
        long processingDocs = documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.PROCESSING);
        long failedDocs = documentRepository.countByWorkspaceIdAndStatus(workspaceId, DocumentStatus.FAILED);
        long totalChunks = chunkStore.countChunksByWorkspace(workspaceId);
        long embeddedChunks = chunkStore.countEmbeddedChunksByWorkspace(workspaceId);

        return new KnowledgeStatsResponse(
                totalDocs,
                indexedDocs,
                processingDocs,
                failedDocs,
                totalChunks,
                embeddedChunks,
                embeddingClient.providerName(),
                answerSynthesisClient.providerName()
        );
    }

    @Transactional(readOnly = true)
    public DocumentPreviewResponse getDocumentPreview(UUID workspaceId, UUID documentId, UUID userId) {
        workspaceAccessService.requireAccess(workspaceId, userId, WorkspaceRole.VIEWER);

        Document document = documentRepository.findByIdAndWorkspaceId(documentId, workspaceId)
                .orElseThrow(() -> ApiException.notFound("Document not found"));

        List<ChunkPreview> chunks = chunkStore.findChunksByDocument(workspaceId, documentId);
        return new DocumentPreviewResponse(
                document.getId(),
                document.getOriginalFilename(),
                document.getContentType(),
                document.getSizeBytes(),
                document.getStatus(),
                document.getErrorMessage(),
                chunks
        );
    }

    private static String validateQuery(String rawQuery) {
        if (rawQuery == null || rawQuery.trim().length() < 2) {
            throw ApiException.badRequest("Search query must be at least 2 characters");
        }
        String trimmed = rawQuery.trim();
        if (trimmed.length() > 500) {
            throw ApiException.badRequest("Search query must not exceed 500 characters");
        }
        return trimmed;
    }

    private int resolveLimit(Integer requestedLimit) {
        int base = requestedLimit != null ? requestedLimit : properties.searchDefaultLimit();
        return Math.max(1, Math.min(MAX_SEARCH_LIMIT, base));
    }
}
