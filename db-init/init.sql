-- 啟用 pgvector
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS doc_chunks (
      id        BIGSERIAL PRIMARY KEY,
      file_id   TEXT NOT NULL,
      chunk_id  TEXT NOT NULL,
      content   TEXT NOT NULL,
      embedding VECTOR(1536) NOT NULL,
      UNIQUE(file_id, chunk_id)
);

CREATE INDEX IF NOT EXISTS idx_doc_chunks_embedding_cosine
    ON doc_chunks
    USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

ANALYZE doc_chunks;