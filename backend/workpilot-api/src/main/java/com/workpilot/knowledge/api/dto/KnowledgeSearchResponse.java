package com.workpilot.knowledge.api.dto;

import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import java.util.List;

/**
 * Search response containing ranked workspace document chunks.
 */
public record KnowledgeSearchResponse(
        String query,
        String searchMode,
        int totalHits,
        List<KnowledgeSearchHit> hits
) {
}
