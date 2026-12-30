package com.workpilot.knowledge.api.dto;

import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import java.util.List;

/**
 * Grounded Q&amp;A response backed by retrieved workspace chunks.
 */
public record KnowledgeAskResponse(
        String question,
        String answer,
        boolean aiGenerated,
        String chatProvider,
        String searchMode,
        List<KnowledgeSearchHit> citations
) {
}
