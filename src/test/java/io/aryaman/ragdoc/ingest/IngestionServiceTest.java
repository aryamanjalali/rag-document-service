package io.aryaman.ragdoc.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.aryaman.ragdoc.embed.HashingEmbeddingClient;
import io.aryaman.ragdoc.retrieve.ChunkRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IngestionServiceTest {

    @Mock
    private ChunkRepository repository;

    private final Chunker chunker = new Chunker(200, 40);
    private final HashingEmbeddingClient embeddings = new HashingEmbeddingClient(32);

    @Test
    @DisplayName("stores one embedding per chunk, in the same order")
    void storesParallelChunksAndEmbeddings() {
        UUID documentId = UUID.randomUUID();
        when(repository.saveDocument(anyString(), any())).thenReturn(documentId);
        var service = new IngestionService(chunker, embeddings, repository);

        var result = service.ingest("Runbook", "https://example.test/runbook", "step one. ".repeat(80));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Chunk>> chunks = ArgumentCaptor.forClass(List.class);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<float[]>> vectors = ArgumentCaptor.forClass(List.class);

        verify(repository).saveChunks(any(), chunks.capture(), vectors.capture());

        assertThat(chunks.getValue()).hasSameSizeAs(vectors.getValue());
        assertThat(result.chunkCount()).isEqualTo(chunks.getValue().size());
        assertThat(result.documentId()).isEqualTo(documentId);
    }

    @Test
    @DisplayName("a blank document fails before anything is written")
    void blankDocumentIsRejectedBeforeAnyWrite() {
        var service = new IngestionService(chunker, embeddings, repository);

        assertThatThrownBy(() -> service.ingest("Empty", null, "   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no chunks");

        verify(repository, never()).saveDocument(anyString(), any());
        verify(repository, never()).saveChunks(any(), any(), any());
    }

    @Test
    @DisplayName("every stored vector has the embedder's dimension")
    void storedVectorsHaveConsistentDimension() {
        when(repository.saveDocument(anyString(), any())).thenReturn(UUID.randomUUID());
        var service = new IngestionService(chunker, embeddings, repository);

        service.ingest("Doc", null, "content ".repeat(100));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<float[]>> vectors = ArgumentCaptor.forClass(List.class);
        verify(repository).saveChunks(any(), any(), vectors.capture());

        assertThat(vectors.getValue()).allSatisfy(vector -> assertThat(vector).hasSize(32));
    }
}
