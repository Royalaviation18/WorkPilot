package com.workpilot.knowledge.repository;

import com.workpilot.knowledge.api.dto.DocumentPreviewResponse.ChunkPreview;
import java.util.List;
import java.util.UUID;

/**
 * Storage and retrieval port for workspace document chunks and pgvector embeddings.
 */
public interface KnowledgeChunkStore {

    void replaceDocumentChunks(UUID documentId, List<DocumentChunkRecord> chunks);

    List<KnowledgeSearchHit> searchFullText(UUID workspaceId, String query, int limit);

    List<KnowledgeSearchHit> searchHybrid(UUID workspaceId, String query, float[] queryVector, int limit);

    List<ChunkPreview> findChunksByDocument(UUID workspaceId, UUID documentId);

    long countChunksByWorkspace(UUID workspaceId);

    long countEmbeddedChunksByWorkspace(UUID workspaceId);
}
