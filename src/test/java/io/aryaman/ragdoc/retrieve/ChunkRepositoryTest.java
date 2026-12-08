package io.aryaman.ragdoc.retrieve;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChunkRepositoryTest {

    @Test
    @DisplayName("renders the bracketed literal pgvector parses")
    void rendersVectorLiteral() {
        assertThat(ChunkRepository.toVectorLiteral(new float[] {0.5f, -0.25f}))
                .isEqualTo("[0.5,-0.25]");
    }

    @Test
    void rendersSingleElementVector() {
        assertThat(ChunkRepository.toVectorLiteral(new float[] {1.0f})).isEqualTo("[1.0]");
    }

    @Test
    @DisplayName("an empty vector still renders as valid syntax rather than malformed SQL")
    void rendersEmptyVector() {
        assertThat(ChunkRepository.toVectorLiteral(new float[] {})).isEqualTo("[]");
    }

    @Test
    @DisplayName("no spaces, which pgvector rejects in some versions")
    void literalContainsNoWhitespace() {
        String literal = ChunkRepository.toVectorLiteral(new float[] {0.1f, 0.2f, 0.3f});
        assertThat(literal).doesNotContain(" ");
    }
}
