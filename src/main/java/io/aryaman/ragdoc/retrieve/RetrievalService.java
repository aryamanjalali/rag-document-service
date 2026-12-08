package io.aryaman.ragdoc.retrieve;

import io.aryaman.ragdoc.embed.EmbeddingClient;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Retrieves the chunks most likely to answer a question.
 *
 * <p>Dense retrieval alone reliably misses exact terms: an identifier, a drug
 * name, a version number. The reranking step here mixes the vector score with a
 * lexical overlap score so that a chunk containing the query's rare terms is not
 * ranked below one that is merely topically close. It is a deliberately simple
 * stand-in for a cross-encoder reranker, and the weighting is a single constant
 * so it can be tuned against an evaluation set rather than by feel.
 */
@Service
public class RetrievalService {

    /** Weight given to the dense score; the remainder goes to lexical overlap. */
    static final double DENSE_WEIGHT = 0.75;

    /** Over-fetch factor before reranking, so reranking has something to reorder. */
    static final int CANDIDATE_MULTIPLIER = 4;

    private final ChunkRepository repository;
    private final EmbeddingClient embeddingClient;

    public RetrievalService(ChunkRepository repository, EmbeddingClient embeddingClient) {
        this.repository = repository;
        this.embeddingClient = embeddingClient;
    }

    public List<RetrievedChunk> retrieve(String query, int topK) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("query must not be blank");
        }
        if (topK <= 0) {
            throw new IllegalArgumentException("topK must be positive, got " + topK);
        }

        float[] queryVector = embeddingClient.embed(query);
        List<RetrievedChunk> candidates =
                repository.findNearest(queryVector, topK * CANDIDATE_MULTIPLIER);

        return rerank(query, candidates, topK);
    }

    /**
     * Blends the dense score with lexical overlap and returns the best {@code topK}.
     * Package-private so it can be tested without a database.
     */
    static List<RetrievedChunk> rerank(String query, List<RetrievedChunk> candidates, int topK) {
        Set<String> queryTerms = tokenise(query);

        return candidates.stream()
                .map(candidate -> {
                    double lexical = lexicalOverlap(queryTerms, candidate.content());
                    double blended = DENSE_WEIGHT * candidate.score() + (1 - DENSE_WEIGHT) * lexical;
                    return new RetrievedChunk(
                            candidate.chunkId(),
                            candidate.documentId(),
                            candidate.documentTitle(),
                            candidate.chunkIndex(),
                            candidate.startOffset(),
                            candidate.endOffset(),
                            candidate.content(),
                            blended);
                })
                .sorted((a, b) -> Double.compare(b.score(), a.score()))
                .limit(topK)
                .toList();
    }

    /** Fraction of the query's distinct terms that appear in the chunk. */
    static double lexicalOverlap(Set<String> queryTerms, String content) {
        if (queryTerms.isEmpty()) {
            return 0.0;
        }
        Set<String> contentTerms = tokenise(content);
        long matches = queryTerms.stream().filter(contentTerms::contains).count();
        return (double) matches / queryTerms.size();
    }

    static Set<String> tokenise(String text) {
        if (text == null || text.isBlank()) {
            return Set.of();
        }
        return java.util.Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(token -> !token.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
