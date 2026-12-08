package io.aryaman.ragdoc.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Tunables for chunking and embedding.
 *
 * <p>These are configuration rather than constants because they are the knobs
 * you actually turn when retrieval quality is poor, and changing them should not
 * require a rebuild.
 */
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private final Chunking chunking = new Chunking();
    private final Embedding embedding = new Embedding();

    public Chunking getChunking() {
        return chunking;
    }

    public Embedding getEmbedding() {
        return embedding;
    }

    public static class Chunking {
        /** Maximum characters per chunk. */
        private int maxChars = 1200;
        /** Characters repeated between adjacent chunks. Must be < maxChars. */
        private int overlapChars = 200;

        public int getMaxChars() {
            return maxChars;
        }

        public void setMaxChars(int maxChars) {
            this.maxChars = maxChars;
        }

        public int getOverlapChars() {
            return overlapChars;
        }

        public void setOverlapChars(int overlapChars) {
            this.overlapChars = overlapChars;
        }
    }

    public static class Embedding {
        /** "hashing" (offline, default) or "openai". */
        private String provider = "hashing";
        /** Must match the vector(...) width in the Flyway migration. */
        private int dimension = 1536;
        private String model = "text-embedding-3-small";
        private String apiKey = "";
        private String baseUrl = "https://api.openai.com";

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public int getDimension() {
            return dimension;
        }

        public void setDimension(int dimension) {
            this.dimension = dimension;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }
    }
}
