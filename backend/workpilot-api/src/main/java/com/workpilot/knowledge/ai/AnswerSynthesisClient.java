package com.workpilot.knowledge.ai;

import com.workpilot.knowledge.repository.KnowledgeSearchHit;
import java.util.List;

/**
 * Synthesizes grounded workspace answers from retrieved document chunks.
 */
public interface AnswerSynthesisClient {

    boolean isEnabled();

    String providerName();

    String synthesize(String question, List<KnowledgeSearchHit> hits);
}
