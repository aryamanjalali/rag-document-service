package io.aryaman.ragdoc.ingest;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a document into overlapping chunks on word boundaries.
 *
 * <p>Chunking is the decision that quietly determines retrieval quality. Split
 * too small and a chunk loses the context that makes it answerable; split too
 * large and the embedding averages away the part that actually matched. The
 * overlap exists so a fact that straddles a boundary still appears whole in at
 * least one chunk.
 *
 * <p>This class is deliberately a pure function of its inputs: no Spring, no
 * database, no clock. That is what makes the behaviour testable, and the tests
 * in {@code ChunkerTest} are the ones that matter most in this service.
 */
public final class Chunker {

    private final int maxChars;
    private final int overlapChars;

    public Chunker(int maxChars, int overlapChars) {
        if (maxChars <= 0) {
            throw new IllegalArgumentException("maxChars must be positive, got " + maxChars);
        }
        if (overlapChars < 0) {
            throw new IllegalArgumentException("overlapChars must not be negative, got " + overlapChars);
        }
        if (overlapChars >= maxChars) {
            // Without this guard the window would fail to advance and chunking
            // would not terminate.
            throw new IllegalArgumentException(
                    "overlapChars (" + overlapChars + ") must be smaller than maxChars (" + maxChars + ")");
        }
        this.maxChars = maxChars;
        this.overlapChars = overlapChars;
    }

    /**
     * @param document raw document text; may contain any whitespace
     * @return chunks in document order, never empty for non-blank input
     */
    public List<Chunk> chunk(String document) {
        if (document == null || document.isBlank()) {
            return List.of();
        }

        final String text = document.strip();
        final List<Chunk> chunks = new ArrayList<>();

        int cursor = 0;
        int index = 0;

        while (cursor < text.length()) {
            int end = Math.min(cursor + maxChars, text.length());

            // Prefer to break on a word boundary rather than mid-token, unless
            // doing so would leave an unreasonably short chunk.
            if (end < text.length()) {
                int boundary = text.lastIndexOf(' ', end);
                if (boundary > cursor + (maxChars / 2)) {
                    end = boundary;
                }
            }

            String slice = text.substring(cursor, end).strip();
            if (!slice.isBlank()) {
                chunks.add(new Chunk(index++, cursor, end, slice));
            }

            if (end >= text.length()) {
                break;
            }

            int next = end - overlapChars;
            // Guarantee forward progress even when the overlap would push the
            // cursor backwards past a short chunk.
            cursor = Math.max(next, cursor + 1);
        }

        return List.copyOf(chunks);
    }

    public int maxChars() {
        return maxChars;
    }

    public int overlapChars() {
        return overlapChars;
    }
}
