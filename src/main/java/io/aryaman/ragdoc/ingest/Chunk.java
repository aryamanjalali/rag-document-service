package io.aryaman.ragdoc.ingest;

/**
 * One slice of a source document, with the character offsets it came from.
 *
 * <p>Offsets are kept so that a retrieved chunk can be traced back to the exact
 * span of the original document. Without them a citation is only as good as the
 * chunk text, which is not enough to verify an answer against its source.
 */
public record Chunk(int index, int startOffset, int endOffset, String text) {

    public Chunk {
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
        if (startOffset < 0 || endOffset < startOffset) {
            throw new IllegalArgumentException(
                    "invalid offsets: start=" + startOffset + " end=" + endOffset);
        }
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("chunk text must not be blank");
        }
    }

    public int length() {
        return endOffset - startOffset;
    }
}
