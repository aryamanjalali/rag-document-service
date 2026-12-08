package io.aryaman.ragdoc.retrieve;

import io.aryaman.ragdoc.ingest.Chunk;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence for documents and their embedded chunks, on PostgreSQL with the
 * pgvector extension.
 *
 * <p>Written against {@link JdbcTemplate} rather than an ORM on purpose. The
 * similarity query is the core of this service, and it is clearer and easier to
 * reason about as the SQL that actually runs than as a mapping that generates
 * it. Vectors are passed as a literal cast to {@code vector}, which is how
 * pgvector expects them over JDBC.
 */
@Repository
public class ChunkRepository {

    private final JdbcTemplate jdbc;

    public ChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID saveDocument(String title, String source) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO documents (id, title, source) VALUES (?, ?, ?)",
                id, title, source);
        return id;
    }

    /**
     * Inserts chunks and their vectors in one batch.
     *
     * @param embeddings must be parallel to {@code chunks}
     */
    @Transactional
    public void saveChunks(UUID documentId, List<Chunk> chunks, List<float[]> embeddings) {
        if (chunks.size() != embeddings.size()) {
            throw new IllegalArgumentException(
                    "chunks (" + chunks.size() + ") and embeddings (" + embeddings.size() + ") must be parallel");
        }

        List<Object[]> batchArgs = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            Chunk chunk = chunks.get(i);
            batchArgs.add(new Object[] {
                documentId,
                chunk.index(),
                chunk.startOffset(),
                chunk.endOffset(),
                chunk.text(),
                toVectorLiteral(embeddings.get(i))
            });
        }

        jdbc.batchUpdate(
                "INSERT INTO chunks (document_id, chunk_index, start_offset, end_offset, content, embedding) "
                        + "VALUES (?, ?, ?, ?, ?, ?::vector)",
                batchArgs);
    }

    /**
     * Nearest neighbours by cosine distance.
     *
     * <p>pgvector's {@code <=>} operator is cosine <em>distance</em>, so the
     * score returned here is {@code 1 - distance} to give the usual
     * "higher is better" similarity.
     */
    public List<RetrievedChunk> findNearest(float[] queryEmbedding, int limit) {
        String sql = """
                SELECT c.id,
                       c.document_id,
                       d.title,
                       c.chunk_index,
                       c.start_offset,
                       c.end_offset,
                       c.content,
                       1 - (c.embedding <=> ?::vector) AS score
                  FROM chunks c
                  JOIN documents d ON d.id = c.document_id
                 ORDER BY c.embedding <=> ?::vector
                 LIMIT ?
                """;

        String literal = toVectorLiteral(queryEmbedding);

        return jdbc.query(
                sql,
                (rs, rowNum) -> new RetrievedChunk(
                        rs.getLong("id"),
                        rs.getObject("document_id", UUID.class),
                        rs.getString("title"),
                        rs.getInt("chunk_index"),
                        rs.getInt("start_offset"),
                        rs.getInt("end_offset"),
                        rs.getString("content"),
                        rs.getDouble("score")),
                literal, literal, limit);
    }

    public long countChunks() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM chunks", Long.class);
        return count == null ? 0L : count;
    }

    /** Renders a vector as the bracketed literal pgvector parses, e.g. {@code [0.1,0.2]}. */
    static String toVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 8 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
