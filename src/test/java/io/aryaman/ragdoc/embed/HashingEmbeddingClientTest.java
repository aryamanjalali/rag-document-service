package io.aryaman.ragdoc.embed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class HashingEmbeddingClientTest {

    private final HashingEmbeddingClient client = new HashingEmbeddingClient(128);

    @Test
    void rejectsNonPositiveDimension() {
        assertThatThrownBy(() -> new HashingEmbeddingClient(0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("every vector has the declared dimension, so it matches the database column")
    void everyVectorHasDeclaredDimension() {
        assertThat(client.embed("anything at all")).hasSize(128);
        assertThat(client.embed("")).hasSize(128);
        assertThat(client.embed(null)).hasSize(128);
    }

    @Test
    @DisplayName("the same text always embeds identically")
    void isDeterministic() {
        assertThat(client.embed("retrieval augmented generation"))
                .isEqualTo(client.embed("retrieval augmented generation"));
    }

    @Test
    @DisplayName("vectors are unit length, so cosine similarity is a dot product")
    void vectorsAreNormalised() {
        float[] vector = client.embed("schema migration with zero downtime");

        double sumOfSquares = 0.0;
        for (float value : vector) {
            sumOfSquares += (double) value * value;
        }

        assertThat(Math.sqrt(sumOfSquares)).isCloseTo(1.0, within(1e-5));
    }

    @Test
    @DisplayName("an empty vector stays all zeros rather than dividing by zero")
    void emptyTextProducesZeroVector() {
        float[] vector = client.embed("   ");
        assertThat(vector).containsOnly(0.0f);
    }

    @Test
    @DisplayName("tokenisation ignores case and punctuation")
    void tokenisationIsCaseAndPunctuationInsensitive() {
        assertThat(client.embed("Postgres, pgvector!")).isEqualTo(client.embed("postgres pgvector"));
    }

    @Test
    @DisplayName("documents sharing vocabulary score higher than unrelated ones")
    void sharedVocabularyScoresHigher() {
        float[] query = client.embed("database migration referential integrity");
        float[] related = client.embed("the migration preserved referential integrity in the database");
        float[] unrelated = client.embed("a pinball physics engine rendering at sixty frames per second");

        assertThat(cosine(query, related)).isGreaterThan(cosine(query, unrelated));
    }

    @Test
    void batchEmbeddingMatchesSingleEmbedding() {
        var batch = client.embedAll(java.util.List.of("first text", "second text"));

        assertThat(batch).hasSize(2);
        assertThat(batch.get(0)).isEqualTo(client.embed("first text"));
        assertThat(batch.get(1)).isEqualTo(client.embed("second text"));
    }

    private static double cosine(float[] a, float[] b) {
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
        }
        return dot;
    }
}
