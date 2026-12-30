package com.workpilot.knowledge.service;

import com.workpilot.knowledge.config.KnowledgeProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Splits normalized document text into overlapping chunks preferring natural paragraph/sentence boundaries.
 */
@Component
public class TextChunker {

    private final int maxChars;
    private final int overlapChars;

    public TextChunker(KnowledgeProperties properties) {
        this.maxChars = Math.max(200, properties.chunkSize());
        this.overlapChars = Math.min(Math.max(0, properties.chunkOverlap()), this.maxChars / 2);
    }

    public List<TextChunk> chunk(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        String cleaned = text.trim();
        if (cleaned.length() <= maxChars) {
            return List.of(new TextChunk(0, cleaned, estimateTokens(cleaned)));
        }

        List<TextChunk> chunks = new ArrayList<>();
        int start = 0;
        int index = 0;

        while (start < cleaned.length()) {
            int maxEnd = Math.min(cleaned.length(), start + maxChars);
            int end = maxEnd == cleaned.length() ? maxEnd : findSplitBoundary(cleaned, start, maxEnd);

            String slice = cleaned.substring(start, end).trim();
            if (!slice.isEmpty()) {
                chunks.add(new TextChunk(index++, slice, estimateTokens(slice)));
            }

            if (end >= cleaned.length()) {
                break;
            }

            int nextStart = Math.max(start + 1, end - overlapChars);
            if (nextStart > 0 && nextStart < cleaned.length()
                    && !Character.isWhitespace(cleaned.charAt(nextStart - 1))
                    && !Character.isWhitespace(cleaned.charAt(nextStart))) {
                int wordEnd = nextStart;
                while (wordEnd < end && !Character.isWhitespace(cleaned.charAt(wordEnd))) {
                    wordEnd++;
                }
                if (wordEnd < end) {
                    nextStart = wordEnd;
                }
            }
            while (nextStart < cleaned.length() && Character.isWhitespace(cleaned.charAt(nextStart))) {
                nextStart++;
            }
            if (nextStart <= start) {
                nextStart = Math.min(cleaned.length(), end);
            }
            start = nextStart;
        }

        return chunks;
    }

    private int findSplitBoundary(String text, int start, int maxEnd) {
        int minPreferred = start + (maxChars / 2);

        int paragraphBreak = text.lastIndexOf("\n\n", maxEnd);
        if (paragraphBreak >= minPreferred) {
            return paragraphBreak;
        }

        int lineBreak = text.lastIndexOf('\n', maxEnd);
        if (lineBreak >= minPreferred) {
            return lineBreak;
        }

        for (int i = maxEnd - 1; i >= minPreferred; i--) {
            char ch = text.charAt(i);
            if ((ch == '.' || ch == '!' || ch == '?')
                    && i + 1 < text.length()
                    && Character.isWhitespace(text.charAt(i + 1))) {
                return i + 1;
            }
        }

        int wordBreak = text.lastIndexOf(' ', maxEnd);
        if (wordBreak >= minPreferred) {
            return wordBreak;
        }

        return maxEnd;
    }

    private static int estimateTokens(String text) {
        return Math.max(1, (text.length() + 3) / 4);
    }

    /**
     * Single indexed chunk produced from extracted document text.
     */
    public record TextChunk(int chunkIndex, String content, int tokenEstimate) {
    }
}
