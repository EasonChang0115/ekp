package com.example.ekp.utils;

import com.pgvector.PGvector;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

@Repository
public class PgVectorRepository {

    private final JdbcTemplate jdbc;

    public PgVectorRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static PGvector toPGvector(float[] v) {
        return new PGvector(v);
    }

    public void upsertChunks(String fileId, List<String> chunks, List<float[]> embeddings) {
        if (chunks == null || embeddings == null || chunks.isEmpty() || embeddings.isEmpty()) return;
        if (chunks.size() != embeddings.size()) throw new IllegalArgumentException("chunks size != embeddings size");

        final String sql =
                "INSERT INTO doc_chunks (file_id, chunk_id, content, embedding) VALUES (?, ?, ?, ?) " +
                        "ON CONFLICT (file_id, chunk_id) DO UPDATE SET content = EXCLUDED.content, embedding = EXCLUDED.embedding";

        final List<Object[]> params = new ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            PGvector vec = toPGvector(embeddings.get(i));
            params.add(new Object[]{fileId, "c" + i, chunks.get(i), vec});
        }

        jdbc.batchUpdate(sql, params, Math.min(params.size(), 500),
                (PreparedStatement ps, Object[] a) -> {
                    ps.setString(1, (String) a[0]);
                    ps.setString(2, (String) a[1]);
                    ps.setString(3, (String) a[2]);
                    ps.setObject(4, a[3]); // PGvector
                }
        );
    }

    public List<DocHit> topK(float[] query, int k) {
        final String sql = """
            SELECT id, file_id, chunk_id, content, (embedding <=> ?) AS distance
            FROM doc_chunks
            ORDER BY embedding <=> ?
            LIMIT ?
            """;
        final PGvector q = toPGvector(query);

        return jdbc.query(sql, ps -> {
            ps.setObject(1, q);
            ps.setObject(2, q);
            ps.setInt(3, k);
        }, rowMapper);
    }

    public List<DocHit> topKByFile(String fileId, float[] query, int k) {
        final String sql = """
            SELECT id, file_id, chunk_id, content, (embedding <=> ?) AS distance
            FROM doc_chunks
            WHERE file_id = ?
            ORDER BY embedding <=> ?
            LIMIT ?
            """;
        final PGvector q = toPGvector(query);

        return jdbc.query(sql, ps -> {
            ps.setObject(1, q);
            ps.setString(2, fileId);
            ps.setObject(3, q);
            ps.setInt(4, k);
        }, rowMapper);
    }

    public int deleteByFileId(String fileId) {
        return jdbc.update("DELETE FROM doc_chunks WHERE file_id = ?", fileId);
    }

    private static final RowMapper<DocHit> rowMapper = (rs, rn) -> new DocHit(
            rs.getLong("id"),
            rs.getString("file_id"),
            rs.getString("chunk_id"),
            rs.getString("content"),
            rs.getFloat("distance")
    );

    public record DocHit(long id, String fileId, String chunkId, String content, float distance) {}
}
