package io.aryaman.ragdoc.embed;

import java.util.List;

/**
 * Turns text into a dense vector.
 *
 * <p>This is an interface rather than a direct call to a provider SDK for one
 * practical reason: the service has to be runnable and testable without a paid
 * API key. {@link HashingEmbeddingClient} satisfies that, and the OpenAI
 * implementation is swapped in by configuration. It also means the embedding
 * provider can change without touching ingestion or retrieval.
 */
public interface EmbeddingClient {

    /** Dimension of every vector this client returns. Must be stable. */
    int dimension();

    float[] embed(String text);

    /**
     * Embeds a batch. Implementations backed by a remote API should override
     * this to issue a single request rather than one per item.
     */
    default List<float[]> embedAll(List<String> texts) {
        return texts.stream().map(this::embed).toList();
    }
}
