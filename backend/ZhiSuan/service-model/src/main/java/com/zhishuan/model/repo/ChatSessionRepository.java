package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ChatSessionRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("title", rs.getString("title"));
        m.put("modelCatalogId", rs.getLong("model_catalog_id"));
        m.put("modelCode", rs.getString("model_code"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public ChatSessionRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listByUser(long userId, int limit) {
        int lim = Math.max(1, Math.min(limit, 200));
        return jdbc.query(
                "SELECT id, user_id, title, model_catalog_id, model_code, created_at, updated_at "
                        + "FROM zs_chat_session WHERE user_id=? ORDER BY updated_at DESC, id DESC LIMIT ?",
                MAPPER, userId, lim
        );
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT id, user_id, title, model_catalog_id, model_code, created_at, updated_at "
                        + "FROM zs_chat_session WHERE id=?",
                MAPPER, id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long userId, String title, long modelCatalogId, String modelCode) {
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_chat_session(user_id, title, model_catalog_id, model_code) VALUES (?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setString(2, title);
            ps.setLong(3, modelCatalogId);
            ps.setString(4, modelCode);
            return ps;
        }, kh);
        Number key = kh.getKey();
        if (key == null) {
            throw new IllegalStateException("insert chat session failed");
        }
        return key.longValue();
    }

    public void touch(long id) {
        jdbc.update("UPDATE zs_chat_session SET updated_at=CURRENT_TIMESTAMP WHERE id=?", id);
    }

    public void updateModel(long id, long modelCatalogId, String modelCode) {
        jdbc.update(
                "UPDATE zs_chat_session SET model_catalog_id=?, model_code=?, updated_at=CURRENT_TIMESTAMP WHERE id=?",
                modelCatalogId, modelCode, id
        );
    }

    public void updateTitle(long id, String title) {
        jdbc.update(
                "UPDATE zs_chat_session SET title=?, updated_at=CURRENT_TIMESTAMP WHERE id=?",
                title, id
        );
    }
}
