package io.aryaman.ragdoc.answer;

import io.aryaman.ragdoc.retrieve.RetrievalService;
import io.aryaman.ragdoc.retrieve.RetrievedChunk;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Answers a question from retrieved context.
 *
 * <p>Two things here are deliberate. First, the answer always carries its
 * citations, because an answer without a traceable source cannot be checked and
 * so cannot be trusted. Second, when nothing retrieves above
 * {@link #MIN_SCORE} the service says it does not know rather than handing a
 * language model unrelated context and letting it improvise: the common failure
 * mode of a RAG system is not a wrong retrieval, it is a confident answer built
 * on one.
 */
@Service
public class AnswerService {

    /** Below this blended score, retrieved context is treated as not relevant. */
    static final double MIN_SCORE = 0.15;

    private final RetrievalService retrievalService;

    public AnswerService(RetrievalService retrievalService) {
        this.retrievalService = retrievalService;
    }

    public Answer answer(String question, int topK) {
        List<RetrievedChunk> retrieved = retrievalService.retrieve(question, topK);
        List<RetrievedChunk> relevant = retrieved.stream()
                .filter(chunk -> chunk.score() >= MIN_SCORE)
                .toList();

        if (relevant.isEmpty()) {
            return new Answer(
                    "No passage in the indexed corpus is relevant enough to answer this question.",
                    List.of(),
                    false);
        }

        return new Answer(buildExtractiveAnswer(relevant), relevant, true);
    }

    /**
     * Builds the answer from the retrieved text itself.
     *
     * <p>A generative step belongs here, taking these passages as context. It is
     * left out so the service has no hard dependency on a chat model: the
     * retrieval and grounding logic is the part worth demonstrating, and it can
     * be evaluated on its own. See the README for where a generator plugs in.
     */
    private String buildExtractiveAnswer(List<RetrievedChunk> relevant) {
        return relevant.stream()
                .map(RetrievedChunk::content)
                .reduce((first, second) -> first + "\n\n" + second)
                .orElse("");
    }

    public record Answer(String text, List<RetrievedChunk> citations, boolean grounded) {}
}
