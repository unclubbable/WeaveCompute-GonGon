package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ChatMessageRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("sessionId", rs.getLong("session_id"));
        m.put("modelCatalogId", rs.getLong("model_catalog_id"));
        m.put("modelCode", rs.getString("model_code"));
        m.put("role", rs.getString("role"));
        m.put("content", rs.getString("content"));
        int tin = rs.getInt("token_in");
        m.put("tokenIn", rs.wasNull() ? null : tin);
        int tout = rs.getInt("token_out");
        m.put("tokenOut", rs.wasNull() ? null : tout);
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        return m;
    };

    public ChatMessageRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listBySession(long sessionId, int limit) {
        int lim = Math.max(1, Math.min(limit, 500));
        return jdbc.query(
                "SELECT id, session_id, model_catalog_id, model_code, role, content, token_in, token_out, created_at "
                        + "FROM zs_chat_message WHERE session_id=? ORDER BY id ASC LIMIT ?",
                MAPPER, sessionId, lim
        );
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT id, session_id, model_catalog_id, model_code, role, content, token_in, token_out, created_at "
                        + "FROM zs_chat_message WHERE id=?",
                MAPPER, id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long sessionId,
                       long modelCatalogId,
                       String modelCode,
                       String role,
                       String content,
                       Integer tokenIn,
                       Integer tokenOut) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_chat_message(session_id, model_catalog_id, model_code, role, content, token_in, token_out) "
                            + "VALUES (?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, sessionId);
            ps.setLong(2, modelCatalogId);
            ps.setString(3, modelCode);
            ps.setString(4, role);
            ps.setString(5, content);
            if (tokenIn == null) {
                ps.setNull(6, Types.INTEGER);
            } else {
                ps.setInt(6, tokenIn);
            }
            if (tokenOut == null) {
                ps.setNull(7, Types.INTEGER);
            } else {
                ps.setInt(7, tokenOut);
            }
            return ps;
        }, kh);
        Number key = kh.getKey();
        if (key == null) {
            throw new IllegalStateException("insert chat message failed");
        }
        return key.longValue();
    }
}
