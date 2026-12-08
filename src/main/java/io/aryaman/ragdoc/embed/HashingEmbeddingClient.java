package io.aryaman.ragdoc.embed;

import java.util.Locale;

/**
 * A deterministic, dependency-free embedding using the hashing trick.
 *
 * <p>Each token is hashed into a bucket and accumulated, then the vector is
 * L2-normalised so cosine similarity is a dot product. This is a bag-of-words
 * model: it has no notion of word order or semantics, so it will not match
 * paraphrases the way a trained model does.
 *
 * <p>It is here so the service runs, and the test suite passes, with no API key
 * and no network. That matters for CI, where a build should not depend on a
 * third-party service being up or on a secret being present in a fork's pull
 * request. It is the default provider; set {@code rag.embedding.provider=openai}
 * for real retrieval quality.
 */
public class HashingEmbeddingClient implements EmbeddingClient {

    private static final int FNV_OFFSET = 0x811C9DC5;
    private static final int FNV_PRIME = 0x01000193;

    private final int dimension;

    public HashingEmbeddingClient(int dimension) {
        if (dimension <= 0) {
            throw new IllegalArgumentException("dimension must be positive, got " + dimension);
        }
        this.dimension = dimension;
    }

    @Override
    public int dimension() {
        return dimension;
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[dimension];
        if (text == null || text.isBlank()) {
            return vector;
        }

        for (String token : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (token.isEmpty()) {
                continue;
            }
            int hash = fnv1a(token);
            int bucket = Math.floorMod(hash, dimension);
            // Sign from a separate bit of the hash keeps collisions from only
            // ever reinforcing each other.
            vector[bucket] += ((hash >>> 31) == 0) ? 1.0f : -1.0f;
        }

        return normalise(vector);
    }

    private static int fnv1a(String token) {
        int hash = FNV_OFFSET;
        for (int i = 0; i < token.length(); i++) {
            hash ^= token.charAt(i);
            hash *= FNV_PRIME;
        }
        return hash;
    }

    private static float[] normalise(float[] vector) {
        double sumOfSquares = 0.0;
        for (float value : vector) {
            sumOfSquares += (double) value * value;
        }
        if (sumOfSquares == 0.0) {
            return vector;
        }
        float norm = (float) Math.sqrt(sumOfSquares);
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= norm;
        }
        return vector;
    }
}
