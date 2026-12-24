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
public class ChannelRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("providerId", rs.getLong("provider_id"));
        m.put("name", rs.getString("name"));
        m.put("baseUrl", rs.getString("base_url"));
        m.put("protocol", rs.getString("protocol"));
        m.put("priority", rs.getInt("priority"));
        m.put("remark", rs.getString("remark"));
        m.put("status", rs.getInt("status"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public ChannelRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> list(Long providerId) {
        if (providerId == null) {
            return jdbc.query("SELECT * FROM zs_channel ORDER BY priority DESC, id DESC", MAPPER);
        }
        return jdbc.query(
                "SELECT * FROM zs_channel WHERE provider_id=? ORDER BY priority DESC, id DESC",
                MAPPER, providerId
        );
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_channel WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long providerId, String name, String baseUrl, String protocol, int priority,
                       String remark, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_channel (provider_id, name, base_url, protocol, priority, remark, status) VALUES (?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, providerId);
            ps.setString(2, name);
            ps.setString(3, baseUrl);
            ps.setString(4, protocol);
            ps.setInt(5, priority);
            ps.setString(6, remark);
            ps.setInt(7, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int update(long id, String name, String baseUrl, String protocol, int priority, String remark, int status) {
        return jdbc.update(
                "UPDATE zs_channel SET name=?, base_url=?, protocol=?, priority=?, remark=?, status=? WHERE id=?",
                name, baseUrl, protocol, priority, remark, status, id
        );
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_channel SET status=? WHERE id=?", status, id);
    }

    public boolean exists(long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(1) FROM zs_channel WHERE id=?", Integer.class, id);
        return n != null && n > 0;
    }
}
