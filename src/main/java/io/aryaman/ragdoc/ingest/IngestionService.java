package io.aryaman.ragdoc.ingest;

import io.aryaman.ragdoc.embed.EmbeddingClient;
import io.aryaman.ragdoc.retrieve.ChunkRepository;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chunks a document, embeds the chunks, and stores both.
 *
 * <p>The whole operation runs in one transaction. A document whose embedding
 * call fails halfway through would otherwise leave a corpus that is partly
 * indexed and silently returns worse answers, which is the kind of failure that
 * is painful to detect later.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final Chunker chunker;
    private final EmbeddingClient embeddingClient;
    private final ChunkRepository repository;

    public IngestionService(Chunker chunker, EmbeddingClient embeddingClient, ChunkRepository repository) {
        this.chunker = chunker;
        this.embeddingClient = embeddingClient;
        this.repository = repository;
    }

    @Transactional
    public IngestionResult ingest(String title, String source, String content) {
        List<Chunk> chunks = chunker.chunk(content);
        if (chunks.isEmpty()) {
            throw new IllegalArgumentException("document produced no chunks; content was blank");
        }

        List<float[]> embeddings = embeddingClient.embedAll(chunks.stream().map(Chunk::text).toList());

        UUID documentId = repository.saveDocument(title, source);
        repository.saveChunks(documentId, chunks, embeddings);

        log.info("ingested document '{}' as {} chunks (id={})", title, chunks.size(), documentId);
        return new IngestionResult(documentId, chunks.size());
    }

    public record IngestionResult(UUID documentId, int chunkCount) {}
}
