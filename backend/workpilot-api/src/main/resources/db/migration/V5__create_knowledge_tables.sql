-- Knowledge schema tables for document chunks, full-text search, and pgvector embeddings
CREATE TABLE IF NOT EXISTS knowledge.document_chunks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id UUID NOT NULL,
    document_id UUID NOT NULL REFERENCES document.documents(id) ON DELETE CASCADE,
    chunk_index INT NOT NULL,
    content TEXT NOT NULL,
    token_estimate INT NOT NULL,
    embedding vector,
    search_vector tsvector GENERATED ALWAYS AS (to_tsvector('english', coalesce(content, ''))) STORED,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (document_id, chunk_index)
);

CREATE INDEX IF NOT EXISTS idx_document_chunks_workspace_doc
    ON knowledge.document_chunks(workspace_id, document_id, chunk_index);

CREATE INDEX IF NOT EXISTS idx_document_chunks_search_vector
    ON knowledge.document_chunks USING GIN (search_vector);
