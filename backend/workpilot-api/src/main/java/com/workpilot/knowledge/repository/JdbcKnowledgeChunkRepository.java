package com.workpilot.knowledge.repository;

import com.workpilot.knowledge.api.dto.DocumentPreviewResponse.ChunkPreview;
import java.sql.Types;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

/**
 * PostgreSQL + pgvector implementation of {@link KnowledgeChunkStore}.
 */
@Repository
public class JdbcKnowledgeChunkRepository implements KnowledgeChunkStore {

    private static final RowMapper<KnowledgeSearchHit> HIT_ROW_MAPPER = (rs, rowNum) -> new KnowledgeSearchHit(
            UUID.fromString(rs.getString("chunk_id")),
            UUID.fromString(rs.getString("document_id")),
            rs.getString("document_filename"),
            rs.getInt("chunk_index"),
            rs.getString("content"),
            rs.getString("snippet"),
            rs.getDouble("score"),
            rs.getString("match_type")
    );

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public JdbcKnowledgeChunkRepository(NamedParameterJdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void replaceDocumentChunks(UUID documentId, List<DocumentChunkRecord> chunks) {
        jdbcTemplate.update(
                "DELETE FROM knowledge.document_chunks WHERE document_id = :documentId",
                new MapSqlParameterSource("documentId", documentId)
        );

        if (chunks == null || chunks.isEmpty()) {
            return;
        }

        String insertSql = """
                INSERT INTO knowledge.document_chunks (
                    id, workspace_id, document_id, chunk_index, content, token_estimate, embedding
                ) VALUES (
                    :id, :workspaceId, :documentId, :chunkIndex, :content, :tokenEstimate, cast(:embedding as vector)
                )
                """;

        SqlParameterSource[] batch = chunks.stream()
                .map(chunk -> new MapSqlParameterSource()
                        .addValue("id", chunk.id())
                        .addValue("workspaceId", chunk.workspaceId())
                        .addValue("documentId", chunk.documentId())
                        .addValue("chunkIndex", chunk.chunkIndex())
                        .addValue("content", chunk.content())
                        .addValue("tokenEstimate", chunk.tokenEstimate())
                        .addValue("embedding", toVectorLiteral(chunk.embedding()), Types.VARCHAR))
                .toArray(SqlParameterSource[]::new);

        jdbcTemplate.batchUpdate(insertSql, batch);
    }

    @Override
    public List<KnowledgeSearchHit> searchFullText(UUID workspaceId, String query, int limit) {
        String sql = """
                WITH ranked AS (
                    SELECT
                        c.id AS chunk_id,
                        c.document_id,
                        d.original_filename AS document_filename,
                        c.chunk_index,
                        c.content,
                        COALESCE(
                            NULLIF(
                                ts_headline(
                                    'english',
                                    c.content,
                                    websearch_to_tsquery('english', :query),
                                    'MaxWords=45, MinWords=15, ShortWord=3, HighlightAll=false, StartSel=**, StopSel=**'
                                ),
                                ''
                            ),
                            LEFT(c.content, 240)
                        ) AS snippet,
                        COALESCE(ts_rank_cd(c.search_vector, websearch_to_tsquery('english', :query)), 0.0) AS fts_score,
                        CASE WHEN c.content ILIKE :likePattern ESCAPE '\\' THEN 0.25 ELSE 0.0 END AS ilike_score
                    FROM knowledge.document_chunks c
                    JOIN document.documents d ON d.id = c.document_id
                    WHERE c.workspace_id = :workspaceId
                      AND d.status = 'INDEXED'
                      AND (
                          c.search_vector @@ websearch_to_tsquery('english', :query)
                          OR c.content ILIKE :likePattern ESCAPE '\\'
                      )
                )
                SELECT
                    chunk_id,
                    document_id,
                    document_filename,
                    chunk_index,
                    content,
                    snippet,
                    GREATEST(fts_score, ilike_score) AS score,
                    CASE WHEN fts_score > 0 THEN 'FULL_TEXT' ELSE 'KEYWORD' END AS match_type
                FROM ranked
                ORDER BY score DESC, chunk_index ASC
                LIMIT :limit
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("workspaceId", workspaceId)
                .addValue("query", query)
                .addValue("likePattern", buildLikePattern(query))
                .addValue("limit", limit);

        return jdbcTemplate.query(sql, params, HIT_ROW_MAPPER);
    }

    @Override
    public List<KnowledgeSearchHit> searchHybrid(UUID workspaceId, String query, float[] queryVector, int limit) {
        if (queryVector == null || queryVector.length == 0) {
            return searchFullText(workspaceId, query, limit);
        }

        String sql = """
                WITH ranked AS (
                    SELECT
                        c.id AS chunk_id,
                        c.document_id,
                        d.original_filename AS document_filename,
                        c.chunk_index,
                        c.content,
                        COALESCE(
                            NULLIF(
                                ts_headline(
                                    'english',
                                    c.content,
                                    websearch_to_tsquery('english', :query),
                                    'MaxWords=45, MinWords=15, ShortWord=3, HighlightAll=false, StartSel=**, StopSel=**'
                                ),
                                ''
                            ),
                            LEFT(c.content, 240)
                        ) AS snippet,
                        COALESCE(ts_rank_cd(c.search_vector, websearch_to_tsquery('english', :query)), 0.0) AS fts_score,
                        CASE
                            WHEN c.embedding IS NOT NULL AND vector_dims(c.embedding) = :dims
                                THEN GREATEST(0.0, 1.0 - (c.embedding <=> cast(:queryVector as vector)))
                            ELSE 0.0
                        END AS vec_score,
                        CASE WHEN c.content ILIKE :likePattern ESCAPE '\\' THEN 1 ELSE 0 END AS ilike_hit
                    FROM knowledge.document_chunks c
                    JOIN document.documents d ON d.id = c.document_id
                    WHERE c.workspace_id = :workspaceId
                      AND d.status = 'INDEXED'
                      AND (
                          c.search_vector @@ websearch_to_tsquery('english', :query)
                          OR c.content ILIKE :likePattern ESCAPE '\\'
                          OR (c.embedding IS NOT NULL AND vector_dims(c.embedding) = :dims)
                      )
                )
                SELECT
                    chunk_id,
                    document_id,
                    document_filename,
                    chunk_index,
                    content,
                    snippet,
                    (vec_score * 0.70 + LEAST(fts_score, 1.0) * 0.25 + ilike_hit * 0.05) AS score,
                    CASE
                        WHEN vec_score >= 0.20 AND fts_score > 0 THEN 'HYBRID'
                        WHEN vec_score >= 0.20 THEN 'VECTOR'
                        WHEN fts_score > 0 THEN 'FULL_TEXT'
                        ELSE 'KEYWORD'
                    END AS match_type
                FROM ranked
                WHERE vec_score >= 0.20 OR fts_score > 0 OR ilike_hit = 1
                ORDER BY score DESC, chunk_index ASC
                LIMIT :limit
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("workspaceId", workspaceId)
                .addValue("query", query)
                .addValue("likePattern", buildLikePattern(query))
                .addValue("queryVector", toVectorLiteral(queryVector), Types.VARCHAR)
                .addValue("dims", queryVector.length)
                .addValue("limit", limit);

        return jdbcTemplate.query(sql, params, HIT_ROW_MAPPER);
    }

    @Override
    public List<ChunkPreview> findChunksByDocument(UUID workspaceId, UUID documentId) {
        String sql = """
                SELECT id, chunk_index, content, token_estimate
                FROM knowledge.document_chunks
                WHERE workspace_id = :workspaceId
                  AND document_id = :documentId
                ORDER BY chunk_index ASC
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("workspaceId", workspaceId)
                .addValue("documentId", documentId);
        return jdbcTemplate.query(
                sql,
                params,
                (rs, rowNum) -> new ChunkPreview(
                        UUID.fromString(rs.getString("id")),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getInt("token_estimate")
                )
        );
    }

    @Override
    public long countChunksByWorkspace(UUID workspaceId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge.document_chunks WHERE workspace_id = :workspaceId",
                new MapSqlParameterSource("workspaceId", workspaceId),
                Long.class
        );
        return count == null ? 0L : count;
    }

    @Override
    public long countEmbeddedChunksByWorkspace(UUID workspaceId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM knowledge.document_chunks WHERE workspace_id = :workspaceId AND embedding IS NOT NULL",
                new MapSqlParameterSource("workspaceId", workspaceId),
                Long.class
        );
        return count == null ? 0L : count;
    }

    private static String toVectorLiteral(float[] embedding) {
        if (embedding == null || embedding.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder(embedding.length * 8 + 2);
        sb.append('[');
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(embedding[i]);
        }
        sb.append(']');
        return sb.toString();
    }

    private static String buildLikePattern(String query) {
        String escaped = query.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
