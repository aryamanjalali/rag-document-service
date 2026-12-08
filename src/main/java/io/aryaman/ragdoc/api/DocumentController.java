package io.aryaman.ragdoc.api;

import io.aryaman.ragdoc.answer.AnswerService;
import io.aryaman.ragdoc.ingest.IngestionService;
import io.aryaman.ragdoc.retrieve.RetrievalService;
import io.aryaman.ragdoc.retrieve.RetrievedChunk;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Documents", description = "Ingest documents and ask questions against them")
public class DocumentController {

    private final IngestionService ingestionService;
    private final RetrievalService retrievalService;
    private final AnswerService answerService;

    public DocumentController(
            IngestionService ingestionService,
            RetrievalService retrievalService,
            AnswerService answerService) {
        this.ingestionService = ingestionService;
        this.retrievalService = retrievalService;
        this.answerService = answerService;
    }

    @PostMapping("/documents")
    @Operation(summary = "Chunk, embed and index a document")
    public ResponseEntity<IngestResponse> ingest(@Valid @RequestBody IngestRequest request) {
        var result = ingestionService.ingest(request.title(), request.source(), request.content());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new IngestResponse(result.documentId().toString(), result.chunkCount()));
    }

    @GetMapping("/search")
    @Operation(summary = "Retrieve the passages most similar to a query")
    public List<RetrievedChunk> search(
            @RequestParam @NotBlank String q,
            @RequestParam(defaultValue = "5") @Min(1) @Max(50) int topK) {
        return retrievalService.retrieve(q, topK);
    }

    @PostMapping("/ask")
    @Operation(summary = "Answer a question from the indexed corpus, with citations")
    public AnswerService.Answer ask(@Valid @RequestBody AskRequest request) {
        return answerService.answer(request.question(), request.topK());
    }

    public record IngestRequest(
            @NotBlank String title,
            String source,
            @NotBlank String content) {}

    public record IngestResponse(String documentId, int chunkCount) {}

    public record AskRequest(
            @NotBlank String question,
            @Min(1) @Max(50) int topK) {

        public AskRequest {
            if (topK == 0) {
                topK = 5;
            }
        }
    }
}
