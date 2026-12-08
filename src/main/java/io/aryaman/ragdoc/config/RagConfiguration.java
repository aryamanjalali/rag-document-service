package io.aryaman.ragdoc.config;

import io.aryaman.ragdoc.embed.EmbeddingClient;
import io.aryaman.ragdoc.embed.HashingEmbeddingClient;
import io.aryaman.ragdoc.embed.OpenAiEmbeddingClient;
import io.aryaman.ragdoc.ingest.Chunker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

@Configuration
public class RagConfiguration {

    private static final Logger log = LoggerFactory.getLogger(RagConfiguration.class);

    @Bean
    public Chunker chunker(RagProperties properties) {
        return new Chunker(
                properties.getChunking().getMaxChars(),
                properties.getChunking().getOverlapChars());
    }

    @Bean
    public EmbeddingClient embeddingClient(RagProperties properties, RestClient.Builder builder) {
        RagProperties.Embedding config = properties.getEmbedding();

        if ("openai".equalsIgnoreCase(config.getProvider())) {
            if (config.getApiKey() == null || config.getApiKey().isBlank()) {
                throw new IllegalStateException(
                        "rag.embedding.provider=openai requires rag.embedding.api-key to be set");
            }
            log.info("using OpenAI embeddings: model={} dimension={}", config.getModel(), config.getDimension());
            RestClient restClient = builder
                    .baseUrl(config.getBaseUrl())
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey())
                    .build();
            return new OpenAiEmbeddingClient(restClient, config.getModel(), config.getDimension());
        }

        log.info("using offline hashing embeddings (dimension={}). Retrieval quality is limited; "
                + "set rag.embedding.provider=openai for semantic matching.", config.getDimension());
        return new HashingEmbeddingClient(config.getDimension());
    }
}
