package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class FileRepository {

    private final JdbcTemplate jdbc;

    /** Metadata only — never SELECT content_b64 for list/history paths. */
    private static final RowMapper<Map<String, Object>> META_MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("bizType", rs.getString("biz_type"));
        long bizId = rs.getLong("biz_id");
        m.put("bizId", rs.wasNull() ? null : bizId);
        m.put("fileName", rs.getString("file_name"));
        m.put("contentType", rs.getString("content_type"));
        m.put("sizeBytes", rs.getLong("size_bytes"));
        m.put("storage", rs.getString("storage"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        return m;
    };

    private static final RowMapper<Map<String, Object>> FULL_MAPPER = (rs, i) -> {
        Map<String, Object> m = META_MAPPER.mapRow(rs, i);
        if (m != null) {
            m.put("contentB64", rs.getString("content_b64"));
        }
        return m;
    };

    private static final String META_COLS =
            "id, biz_type, biz_id, file_name, content_type, size_bytes, storage, created_at";

    public FileRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT " + META_COLS + ", content_b64 FROM zs_file WHERE id=?",
                FULL_MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Insert file body as base64 in DB (all biz types). */
    public long insert(String bizType, Long bizId, String fileName, String contentType,
                       long sizeBytes, String contentB64) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_file (biz_type, biz_id, file_name, content_type, size_bytes, storage, content_b64) "
                            + "VALUES (?,?,?,?,?,'DB',?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, bizType);
            if (bizId == null) {
                ps.setObject(2, null);
            } else {
                ps.setLong(2, bizId);
            }
            ps.setString(3, fileName);
            ps.setString(4, contentType);
            ps.setLong(5, sizeBytes);
            ps.setString(6, contentB64);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int updateBizId(long id, long bizId) {
        return jdbc.update("UPDATE zs_file SET biz_id=? WHERE id=?", bizId, id);
    }

    /**
     * List files belonging to a set of business ids (e.g. chat message ids).
     * Ordered by id so attachments keep their upload order. No content_b64.
     */
    public List<Map<String, Object>> listByBiz(String bizType, List<Long> bizIds) {
        if (bizIds == null || bizIds.isEmpty()) return new ArrayList<>();
        String marks = String.join(",", java.util.Collections.nCopies(bizIds.size(), "?"));
        List<Object> args = new ArrayList<>();
        args.add(bizType);
        args.addAll(bizIds);
        return jdbc.query(
                "SELECT " + META_COLS + " FROM zs_file WHERE biz_type=? AND biz_id IN (" + marks + ") ORDER BY id ASC",
                META_MAPPER, args.toArray()
        );
    }

    public int claimForChatMessage(long id, long userId, long messageId) {
        return jdbc.update(
                "UPDATE zs_file SET biz_type='CHAT_MESSAGE', biz_id=? "
                        + "WHERE id=? AND biz_type='CHAT_UPLOAD' AND biz_id=?",
                messageId, id, userId
        );
    }

    public int deleteById(long id) {
        return jdbc.update("DELETE FROM zs_file WHERE id=?", id);
    }
}
