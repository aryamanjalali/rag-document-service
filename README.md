# rag-document-service

[![CI](https://github.com/aryamanjalali/rag-document-service/actions/workflows/ci.yml/badge.svg)](https://github.com/aryamanjalali/rag-document-service/actions/workflows/ci.yml)

A retrieval-augmented question answering API over a document corpus. Spring Boot
and Java 21, PostgreSQL with pgvector, Flyway migrations, and an answer path that
refuses to answer when nothing relevant was retrieved.

The interesting part of a RAG system is not the call to a language model. It is
everything around it: how documents are split, how retrieval is ranked, and what
the service does when the corpus has no answer. That is what this project is
built around.

---

## Running it

Requires **JDK 21** and Docker. The project targets Java 21; on a newer JDK the
Mockito that ships with Spring Boot 3.3 cannot instrument classes and the mock-based
tests error out. On macOS:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

```bash
docker compose up --build
open http://localhost:8080             # demo UI
open http://localhost:8080/docs        # Swagger UI
```

That starts Postgres with pgvector and the service against it. No API key is
needed — the default embedding provider runs offline (see
[Embeddings](#embeddings)).

The page at `/` is a small browser client for the API: index a document, ask a
question, and see the answer with the passages it used, their similarity scores
and the character offsets they came from. It is also the quickest way to see the
service decline a question it has no basis to answer.

Ingest a document and ask about it:

```bash
curl -X POST localhost:8080/api/v1/documents \
  -H 'Content-Type: application/json' \
  -d '{"title":"Migration runbook","source":"internal",
       "content":"Before each migration, run the catalog audit to list rows that would violate the new constraint. Apply the change in a transaction so a partial failure rolls back cleanly."}'

curl -X POST localhost:8080/api/v1/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"what should run before a migration","topK":3}'
```

Run the tests on their own:

```bash
mvn verify
```

The suite needs no database and no network.

---

## API

| Method | Path                  | Purpose                                            |
| ------ | --------------------- | -------------------------------------------------- |
| `POST` | `/api/v1/documents`   | Chunk, embed and index a document                   |
| `GET`  | `/api/v1/search?q=`   | Retrieve the passages most similar to a query       |
| `POST` | `/api/v1/ask`         | Answer a question from the corpus, with citations   |
| `GET`  | `/actuator/health`    | Liveness and readiness                              |
| `GET`  | `/docs`               | OpenAPI / Swagger UI                                |
| `GET`  | `/`                   | Demo UI                                             |

Every retrieved passage carries its document id, title and the character offsets
it came from, so an answer can be traced back to the exact span it rests on.

---

## How it works

```
POST /documents ──▶ Chunker ──▶ EmbeddingClient ──▶ Postgres (pgvector)
                                                          │
POST /ask ──▶ embed(question) ──▶ ANN search ──▶ rerank ──┘──▶ grounded answer
                                                              or "I don't know"
```

### Chunking

Chunk size is the decision that quietly sets the ceiling on retrieval quality.
Too small and a passage loses the context that made it answerable; too large and
the embedding averages away the part that actually matched. Chunks here are
~1200 characters with 200 characters of overlap, split on word boundaries, and
the overlap exists so a fact that straddles a boundary still appears whole in at
least one chunk.

`Chunker` is a pure function with no Spring, no database and no clock, which is
why it carries the densest tests in the project — including the case where the
overlap is nearly the chunk size, which is where a naive implementation stops
making forward progress and loops forever.

### Embeddings

`EmbeddingClient` has two implementations:

- **`HashingEmbeddingClient`** (default) — the hashing trick, L2-normalised, no
  dependencies and no network. It is a bag of words: it has no notion of word
  order or meaning, so it will not match paraphrases. It exists so the service
  runs and CI passes without a secret, including on pull requests from forks.
- **`OpenAiEmbeddingClient`** — `text-embedding-3-small`, batched into one
  request per ingestion. Set `EMBEDDING_PROVIDER=openai` and `OPENAI_API_KEY`.

The dimension is configuration, not discovery, because the pgvector column is
fixed-width. Changing to a model of a different width needs a new migration, so
a mismatch fails loudly at startup rather than silently corrupting the index.

### Retrieval and reranking

Dense retrieval alone reliably misses exact terms — an identifier, a drug name,
a version number — because they contribute little to a sentence embedding. The
service over-fetches candidates and reranks them on a blend of the vector score
and lexical overlap with the query, so a passage containing the query's rare
terms is not ranked below one that is merely on-topic. There is a test for
exactly that case.

The blend weight is a single named constant rather than a scattered magic
number, so it can be tuned against an evaluation set instead of by feel.

### Grounding

`AnswerService` drops any passage scoring below a threshold, and if nothing
survives it returns `grounded: false` and says so. The characteristic failure of
a RAG system is not a bad retrieval; it is a fluent answer built on one. Handing
a language model unrelated context and trusting it to notice is not a strategy.

### Schema

Two tables. `documents` holds the source, `chunks` holds the text, offsets and
vector. Constraints do the work the application would otherwise have to
remember: offsets must be ordered, chunk indices must be non-negative, and
`(document_id, chunk_index)` is unique so a repeated or partial ingestion fails
at the database rather than showing up later as duplicate search results.

---

## What is deliberately not here

- **A generation step.** Retrieved passages are returned directly rather than
  being summarised by a chat model. The retrieval and grounding logic is the
  part worth demonstrating, and it can be evaluated on its own; a generator
  slots into `AnswerService.buildExtractiveAnswer`.
- **Authentication.** There is no auth layer. Anything exposed beyond localhost
  needs one.
- **Integration tests against a real database.** The repository is covered at the
  unit level only. Testcontainers is the right next step, and would catch
  pgvector-specific issues that mocks cannot.
- **Re-ingestion and deletion.** Documents are append-only; there is no endpoint
  to replace or remove one.

---

## Next

1. Testcontainers integration tests covering the actual similarity query.
2. An evaluation harness: a fixed question set with known-correct passages,
   scored on recall@k, run in CI so a change to chunking or reranking shows up
   as a number rather than an impression.
3. A cross-encoder reranker in place of lexical overlap.
4. Chunk-level deduplication, which matters once the same content is ingested
   from more than one source.
