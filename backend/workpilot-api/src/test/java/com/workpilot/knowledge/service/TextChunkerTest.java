package com.workpilot.knowledge.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.workpilot.knowledge.config.KnowledgeProperties;
import com.workpilot.knowledge.service.TextChunker.TextChunk;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextChunkerTest {

    private final TextChunker chunker = new TextChunker(
            new KnowledgeProperties(220, 40, 8, null, null)
    );

    @Test
    void returnsEmptyListForBlankText() {
        assertThat(chunker.chunk("   \n\n ")).isEmpty();
    }

    @Test
    void keepsShortTextInSingleChunk() {
        List<TextChunk> chunks = chunker.chunk("Short workspace note.");

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).chunkIndex()).isZero();
        assertThat(chunks.get(0).content()).isEqualTo("Short workspace note.");
        assertThat(chunks.get(0).tokenEstimate()).isPositive();
    }

    @Test
    void splitsLongTextWithSequentialIndicesAndOverlap() {
        String p1 = "WorkPilot handles workspace RBAC, RustFS document uploads, and Flyway database migrations cleanly.";
        String p2 = "Each document uploaded triggers an asynchronous event after the database commit completes.";
        String p3 = "The knowledge module extracts plain text, splits paragraphs into chunks, and indexes them.";
        String combined = p1 + "\n\n" + p2 + "\n\n" + p3;

        List<TextChunk> chunks = chunker.chunk(combined);

        assertThat(chunks.size()).isGreaterThanOrEqualTo(2);
        for (int i = 0; i < chunks.size(); i++) {
            assertThat(chunks.get(i).chunkIndex()).isEqualTo(i);
            assertThat(chunks.get(i).content()).isNotBlank();
            assertThat(chunks.get(i).content().length()).isLessThanOrEqualTo(220);
        }
        assertThat(chunks.get(chunks.size() - 1).content()).contains("indexes them.");
        for (int i = 1; i < chunks.size(); i++) {
            String prev = chunks.get(i - 1).content();
            String curr = chunks.get(i).content();
            String firstWord = curr.split("\\s+", 2)[0];
            assertThat(prev).contains(firstWord);
        }
    }
}
