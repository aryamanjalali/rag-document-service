package io.aryaman.ragdoc.retrieve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.aryaman.ragdoc.embed.EmbeddingClient;
import io.aryaman.ragdoc.embed.HashingEmbeddingClient;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RetrievalServiceTest {

    @Mock
    private ChunkRepository repository;

    @Test
    void rejectsBlankQuery() {
        var service = new RetrievalService(repository, new HashingEmbeddingClient(16));

        assertThatThrownBy(() -> service.retrieve("  ", 5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be blank");
    }

    @Test
    void rejectsNonPositiveTopK() {
        var service = new RetrievalService(repository, new HashingEmbeddingClient(16));

        assertThatThrownBy(() -> service.retrieve("a question", 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("over-fetches candidates so reranking has something to reorder")
    void overFetchesBeforeReranking() {
        EmbeddingClient embeddings = new HashingEmbeddingClient(16);
        var service = new RetrievalService(repository, embeddings);
        when(repository.findNearest(any(), anyInt())).thenReturn(List.of());

        service.retrieve("anything", 5);

        ArgumentCaptor<Integer> limit = ArgumentCaptor.forClass(Integer.class);
        verify(repository).findNearest(any(), limit.capture());
        assertThat(limit.getValue()).isEqualTo(5 * RetrievalService.CANDIDATE_MULTIPLIER);
    }

    @Test
    @DisplayName("never returns more than topK after reranking")
    void respectsTopK() {
        List<RetrievedChunk> candidates = List.of(
                chunk(1, "alpha", 0.9),
                chunk(2, "beta", 0.8),
                chunk(3, "gamma", 0.7),
                chunk(4, "delta", 0.6));

        assertThat(RetrievalService.rerank("alpha", candidates, 2)).hasSize(2);
    }

    @Test
    @DisplayName("an exact term match outranks a slightly closer vector that lacks the term")
    void lexicalMatchCanOverturnDenseOrder() {
        // Dense retrieval put the topically-similar chunk marginally ahead, but
        // only the second chunk actually contains the identifier being asked about.
        List<RetrievedChunk> candidates = List.of(
                chunk(1, "general notes about blood pressure medication in adults", 0.62),
                chunk(2, "ramipril is prescribed for hypertension", 0.58));

        List<RetrievedChunk> reranked = RetrievalService.rerank("ramipril", candidates, 2);

        assertThat(reranked.get(0).chunkId()).isEqualTo(2);
    }

    @Test
    @DisplayName("ranking is stable when no query term appears anywhere")
    void fallsBackToDenseOrderWhenNoLexicalSignal() {
        List<RetrievedChunk> candidates = List.of(
                chunk(1, "first passage", 0.5),
                chunk(2, "second passage", 0.9));

        List<RetrievedChunk> reranked = RetrievalService.rerank("zzzz", candidates, 2);

        assertThat(reranked.get(0).chunkId()).isEqualTo(2);
    }

    @Test
    void lexicalOverlapIsFractionOfQueryTermsPresent() {
        var terms = RetrievalService.tokenise("alpha beta gamma delta");

        assertThat(RetrievalService.lexicalOverlap(terms, "alpha beta")).isEqualTo(0.5);
        assertThat(RetrievalService.lexicalOverlap(terms, "nothing here")).isZero();
        assertThat(RetrievalService.lexicalOverlap(terms, "delta gamma beta alpha")).isEqualTo(1.0);
    }

    @Test
    void tokeniseSplitsOnPunctuationAndLowercases() {
        assertThat(RetrievalService.tokenise("Alpha, BETA; gamma!"))
                .containsExactlyInAnyOrder("alpha", "beta", "gamma");
        assertThat(RetrievalService.tokenise("   ")).isEmpty();
        assertThat(RetrievalService.tokenise(null)).isEmpty();
    }

    private static RetrievedChunk chunk(long id, String content, double score) {
        return new RetrievedChunk(id, UUID.randomUUID(), "doc", 0, 0, content.length(), content, score);
    }
}
