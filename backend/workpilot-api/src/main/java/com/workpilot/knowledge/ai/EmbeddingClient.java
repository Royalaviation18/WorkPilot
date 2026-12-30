package com.workpilot.knowledge.ai;

import java.util.List;

/**
 * Generates vector embeddings for document chunks and search queries when configured.
 */
public interface EmbeddingClient {

    boolean isEnabled();

    String providerName();

    float[] embed(String text);

    List<float[]> embedBatch(List<String> texts);
}
