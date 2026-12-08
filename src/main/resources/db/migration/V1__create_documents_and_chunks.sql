-- Schema for the document corpus and its embedded chunks.
--
-- The vector width is fixed at 1536 to match text-embedding-3-small, which is
-- also the default dimension of the offline hashing embedder. Changing the
-- embedding model to one with a different width needs a new migration, not a
-- config change: pgvector columns are fixed-width, and a silent mismatch would
-- corrupt the index rather than fail at startup.

CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE documents (
    id          UUID PRIMARY KEY,
    title       TEXT        NOT NULL,
    source      TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT documents_title_not_blank CHECK (length(btrim(title)) > 0)
);

CREATE TABLE chunks (
    id            BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id   UUID        NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    chunk_index   INTEGER     NOT NULL,
    start_offset  INTEGER     NOT NULL,
    end_offset    INTEGER     NOT NULL,
    content       TEXT        NOT NULL,
    embedding     VECTOR(1536) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT chunks_offsets_ordered CHECK (end_offset >= start_offset),
    CONSTRAINT chunks_index_non_negative CHECK (chunk_index >= 0),
    -- A document must not contain the same chunk index twice. Catches a partial
    -- or repeated ingestion at the database rather than at query time.
    CONSTRAINT chunks_unique_per_document UNIQUE (document_id, chunk_index)
);

CREATE INDEX idx_chunks_document_id ON chunks (document_id);

-- Approximate nearest-neighbour index for cosine distance. ivfflat needs the
-- table to hold data before the list count means anything, so for a small corpus
-- Postgres may still choose a sequential scan; that is expected and correct.
CREATE INDEX idx_chunks_embedding_cosine
    ON chunks USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);
