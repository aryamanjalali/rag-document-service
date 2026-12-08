package io.aryaman.ragdoc.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API metadata for the generated OpenAPI document.
 *
 * <p>Without this springdoc emits "OpenAPI definition v0", which tells a reader
 * nothing about what the service is or which version they are looking at.
 */
@Configuration
public class OpenApiConfig {

    @Value("${spring.application.name:rag-document-service}")
    private String applicationName;

    @Bean
    public OpenAPI apiDocumentation(RagProperties properties) {
        String embedding = properties.getEmbedding().getProvider();

        return new OpenAPI().info(new Info()
                .title("RAG Document Service")
                .version("0.1.0")
                .description("""
                        Retrieval-augmented question answering over an indexed document corpus.

                        Documents are chunked with overlap, embedded, and stored in PostgreSQL \
                        using pgvector. A question is embedded, matched by cosine distance, then \
                        reranked on a blend of the vector score and lexical overlap so that exact \
                        terms are not lost to a merely on-topic passage.

                        Every answer carries the passages it rests on, with document ids and the \
                        character offsets they came from. When nothing retrieves above the \
                        relevance threshold the service reports `grounded: false` rather than \
                        answering from unrelated context.

                        Embedding provider currently in use: **%s**. The offline `hashing` \
                        provider matches shared vocabulary rather than meaning; set \
                        `EMBEDDING_PROVIDER=openai` for semantic retrieval.
                        """.formatted(embedding))
                .contact(new Contact()
                        .name("Aryaman Jalali")
                        .url("https://github.com/aryamanjalali"))
                .license(new License().name("MIT")));
    }
}
