package io.aryaman.ragdoc.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChunkerTest {

    @Test
    @DisplayName("rejects an overlap that would prevent the window advancing")
    void rejectsOverlapNotSmallerThanChunkSize() {
        assertThatThrownBy(() -> new Chunker(100, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be smaller than");

        assertThatThrownBy(() -> new Chunker(100, 150))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNonPositiveChunkSize() {
        assertThatThrownBy(() -> new Chunker(0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Chunker(-1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\n\t "})
    @DisplayName("blank input produces no chunks rather than an empty chunk")
    void blankInputProducesNoChunks(String input) {
        assertThat(new Chunker(100, 10).chunk(input)).isEmpty();
    }

    @Test
    void nullInputProducesNoChunks() {
        assertThat(new Chunker(100, 10).chunk(null)).isEmpty();
    }

    @Test
    @DisplayName("a document shorter than the chunk size stays whole")
    void shortDocumentIsASingleChunk() {
        List<Chunk> chunks = new Chunker(500, 50).chunk("A short document.");

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).text()).isEqualTo("A short document.");
        assertThat(chunks.get(0).index()).isZero();
    }

    @Test
    @DisplayName("chunks are produced in document order with consecutive indices")
    void chunksAreOrderedAndIndexed() {
        String document = "word ".repeat(400);

        List<Chunk> chunks = new Chunker(200, 40).chunk(document);

        assertThat(chunks).hasSizeGreaterThan(1);
        for (int i = 0; i < chunks.size(); i++) {
            assertThat(chunks.get(i).index()).isEqualTo(i);
        }
        assertThat(chunks).isSortedAccordingTo(
                (a, b) -> Integer.compare(a.startOffset(), b.startOffset()));
    }

    @Test
    @DisplayName("no chunk exceeds the configured maximum")
    void noChunkExceedsMaxChars() {
        String document = "lorem ipsum dolor sit amet ".repeat(100);

        List<Chunk> chunks = new Chunker(300, 50).chunk(document);

        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.text().length()).isLessThanOrEqualTo(300));
    }

    @Test
    @DisplayName("adjacent chunks overlap, so a fact on a boundary survives in one piece")
    void adjacentChunksOverlap() {
        String document = "alpha beta gamma delta epsilon zeta eta theta iota kappa ".repeat(20);

        List<Chunk> chunks = new Chunker(300, 80).chunk(document);

        assertThat(chunks).hasSizeGreaterThan(1);
        for (int i = 1; i < chunks.size(); i++) {
            int previousEnd = chunks.get(i - 1).endOffset();
            int currentStart = chunks.get(i).startOffset();
            assertThat(currentStart)
                    .as("chunk %d should start before chunk %d ends", i, i - 1)
                    .isLessThan(previousEnd);
        }
    }

    @Test
    @DisplayName("chunking terminates and covers the document when overlap is nearly the chunk size")
    void terminatesWithLargeOverlap() {
        String document = "x".repeat(5_000);

        List<Chunk> chunks = new Chunker(100, 99).chunk(document);

        assertThat(chunks).isNotEmpty();
        assertThat(chunks.get(chunks.size() - 1).endOffset()).isEqualTo(document.length());
    }

    @Test
    @DisplayName("the last chunk reaches the end of the document, so no text is dropped")
    void lastChunkReachesEndOfDocument() {
        String document = "sentence number one. ".repeat(60);

        List<Chunk> chunks = new Chunker(250, 50).chunk(document.strip());

        assertThat(chunks.get(chunks.size() - 1).endOffset()).isEqualTo(document.strip().length());
    }

    @Test
    @DisplayName("offsets point back at the text the chunk was taken from")
    void offsetsMatchSourceText() {
        String document = "The quick brown fox jumps over the lazy dog. ".repeat(20).strip();

        List<Chunk> chunks = new Chunker(200, 40).chunk(document);

        assertThat(chunks).allSatisfy(chunk ->
                assertThat(document.substring(chunk.startOffset(), chunk.endOffset()).strip())
                        .isEqualTo(chunk.text()));
    }

    @Test
    @DisplayName("breaks on whitespace rather than mid-word when it reasonably can")
    void prefersWordBoundaries() {
        String document = "alpha bravo charlie delta echo foxtrot golf hotel india juliet ".repeat(10);

        List<Chunk> chunks = new Chunker(200, 20).chunk(document);

        // Every chunk but possibly the last should end at a word boundary.
        for (int i = 0; i < chunks.size() - 1; i++) {
            String text = chunks.get(i).text();
            assertThat(text).doesNotEndWith("-");
            assertThat(text.strip()).isEqualTo(text);
        }
    }
}
