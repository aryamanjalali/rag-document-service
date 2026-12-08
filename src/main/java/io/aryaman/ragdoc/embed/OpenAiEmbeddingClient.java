package io.aryaman.ragdoc.embed;

import java.util.List;
import org.springframework.web.client.RestClient;

/**
 * Embeddings from the OpenAI embeddings API.
 *
 * <p>Batches are sent in one request. The dimension is configured rather than
 * discovered, because the database column is a fixed-width vector and a silent
 * dimension change would corrupt the index rather than fail loudly.
 */
public class OpenAiEmbeddingClient implements EmbeddingClient {

    private final RestClient restClient;
    private final String model;
    private final int dimension;

    public OpenAiEmbeddingClient(RestClient restClient, String model, int dimension) {
        this.restClient = restClient;
        this.model = model;
        this.dimension = dimension;
    }

    @Override
    public int dimension() {
        return dimension;
    }

    @Override
    public float[] embed(String text) {
        return embedAll(List.of(text)).get(0);
    }

    @Override
    public List<float[]> embedAll(List<String> texts) {
        if (texts.isEmpty()) {
            return List.of();
        }

        EmbeddingResponse response = restClient.post()
                .uri("/v1/embeddings")
                .body(new EmbeddingRequest(model, texts, dimension))
                .retrieve()
                .body(EmbeddingResponse.class);

        if (response == null || response.data() == null) {
            throw new IllegalStateException("embeddings API returned no data");
        }
        if (response.data().size() != texts.size()) {
            throw new IllegalStateException(
                    "expected " + texts.size() + " embeddings, got " + response.data().size());
        }

        return response.data().stream()
                .sorted((a, b) -> Integer.compare(a.index(), b.index()))
                .map(item -> toFloatArray(item.embedding()))
                .toList();
    }

    private float[] toFloatArray(List<Double> values) {
        if (values.size() != dimension) {
            throw new IllegalStateException(
                    "embedding dimension mismatch: configured " + dimension + ", received " + values.size());
        }
        float[] vector = new float[dimension];
        for (int i = 0; i < dimension; i++) {
            vector[i] = values.get(i).floatValue();
        }
        return vector;
    }

    record EmbeddingRequest(String model, List<String> input, int dimensions) {}

    record EmbeddingResponse(List<Item> data) {
        record Item(int index, List<Double> embedding) {}
    }
}
