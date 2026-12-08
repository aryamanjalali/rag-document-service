package io.aryaman.ragdoc.api;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.aryaman.ragdoc.answer.AnswerService;
import io.aryaman.ragdoc.ingest.IngestionService;
import io.aryaman.ragdoc.retrieve.RetrievalService;
import io.aryaman.ragdoc.retrieve.RetrievedChunk;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Tests the HTTP contract: status codes, response shape and validation.
 * Services are mocked, so a failure here is a failure of the API surface rather
 * than of retrieval.
 */
@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private IngestionService ingestionService;

    @MockBean
    private RetrievalService retrievalService;

    @MockBean
    private AnswerService answerService;

    @Test
    @DisplayName("ingesting a document returns 201 with the id and chunk count")
    void ingestReturnsCreated() throws Exception {
        UUID id = UUID.randomUUID();
        when(ingestionService.ingest(anyString(), anyString(), anyString()))
                .thenReturn(new IngestionService.IngestionResult(id, 7));

        mockMvc.perform(post("/api/v1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Runbook","source":"https://example.test","content":"some text"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.documentId").value(id.toString()))
                .andExpect(jsonPath("$.chunkCount").value(7));
    }

    @Test
    @DisplayName("a document with no title is rejected with 400 and a field-level message")
    void ingestRejectsMissingTitle() throws Exception {
        mockMvc.perform(post("/api/v1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","content":"some text"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("validation failed"))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    @DisplayName("a document with no content is rejected")
    void ingestRejectsMissingContent() throws Exception {
        mockMvc.perform(post("/api/v1/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Runbook","content":""}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("search returns the retrieved passages with their provenance")
    void searchReturnsResults() throws Exception {
        when(retrievalService.retrieve(anyString(), anyInt()))
                .thenReturn(List.of(new RetrievedChunk(
                        1L, UUID.randomUUID(), "Runbook", 0, 0, 12, "some passage", 0.87)));

        mockMvc.perform(get("/api/v1/search").param("q", "passage"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentTitle").value("Runbook"))
                .andExpect(jsonPath("$[0].score").value(0.87))
                .andExpect(jsonPath("$[0].startOffset").value(0));
    }

    @Test
    @DisplayName("an answer with no relevant context says so instead of inventing one")
    void ungroundedAnswerIsMarked() throws Exception {
        when(answerService.answer(anyString(), anyInt()))
                .thenReturn(new AnswerService.Answer("No passage is relevant enough.", List.of(), false));

        mockMvc.perform(post("/api/v1/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"what is the airspeed of a swallow","topK":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(false))
                .andExpect(jsonPath("$.citations").isEmpty());
    }

    @Test
    void askRejectsBlankQuestion() throws Exception {
        mockMvc.perform(post("/api/v1/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"","topK":5}
                                """))
                .andExpect(status().isBadRequest());
    }
}
