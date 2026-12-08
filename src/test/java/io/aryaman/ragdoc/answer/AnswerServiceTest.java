package io.aryaman.ragdoc.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import io.aryaman.ragdoc.retrieve.RetrievalService;
import io.aryaman.ragdoc.retrieve.RetrievedChunk;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnswerServiceTest {

    @Mock
    private RetrievalService retrievalService;

    @Test
    @DisplayName("answers from retrieved context and cites every passage it used")
    void groundedAnswerCitesItsSources() {
        when(retrievalService.retrieve(anyString(), anyInt()))
                .thenReturn(List.of(chunk(1, "ramipril treats hypertension", 0.80)));

        var answer = new AnswerService(retrievalService).answer("ramipril", 5);

        assertThat(answer.grounded()).isTrue();
        assertThat(answer.citations()).hasSize(1);
        assertThat(answer.text()).contains("ramipril treats hypertension");
    }

    @Test
    @DisplayName("says it does not know rather than answering from weak context")
    void refusesToAnswerFromIrrelevantContext() {
        when(retrievalService.retrieve(anyString(), anyInt()))
                .thenReturn(List.of(chunk(1, "unrelated passage", 0.02)));

        var answer = new AnswerService(retrievalService).answer("something else", 5);

        assertThat(answer.grounded()).isFalse();
        assertThat(answer.citations()).isEmpty();
    }

    @Test
    @DisplayName("an empty corpus is not an error, it is an ungrounded answer")
    void emptyRetrievalIsUngrounded() {
        when(retrievalService.retrieve(anyString(), anyInt())).thenReturn(List.of());

        var answer = new AnswerService(retrievalService).answer("anything", 5);

        assertThat(answer.grounded()).isFalse();
    }

    @Test
    @DisplayName("passages below the threshold are dropped from the citations")
    void filtersWeakPassagesOut() {
        when(retrievalService.retrieve(anyString(), anyInt()))
                .thenReturn(List.of(
                        chunk(1, "strong match", 0.70),
                        chunk(2, "weak match", 0.01)));

        var answer = new AnswerService(retrievalService).answer("match", 5);

        assertThat(answer.citations()).hasSize(1);
        assertThat(answer.citations().get(0).chunkId()).isEqualTo(1);
        assertThat(answer.text()).doesNotContain("weak match");
    }

    private static RetrievedChunk chunk(long id, String content, double score) {
        return new RetrievedChunk(id, UUID.randomUUID(), "doc", 0, 0, content.length(), content, score);
    }
}
