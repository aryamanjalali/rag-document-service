package io.aryaman.ragdoc.retrieve;

import java.util.UUID;

/**
 * A chunk returned by retrieval, with the score that selected it and enough
 * provenance to trace it back to its source document and character span.
 */
public record RetrievedChunk(
        long chunkId,
        UUID documentId,
        String documentTitle,
        int chunkIndex,
        int startOffset,
        int endOffset,
        String content,
        double score) {
}
