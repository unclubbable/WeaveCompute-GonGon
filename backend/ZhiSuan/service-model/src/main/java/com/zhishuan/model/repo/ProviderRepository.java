package com.zhishuan.model.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Repository
public class ProviderRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> Map.of(
            "id", rs.getLong("id"),
            "name", rs.getString("name"),
            "shortName", nullToEmpty(rs.getString("short_name")),
            "logoUrl", nullToEmpty(rs.getString("logo_url")),
            "contact", nullToEmpty(rs.getString("contact")),
            "remark", nullToEmpty(rs.getString("remark")),
            "status", rs.getInt("status"),
            "createdAt", toLocal(rs.getTimestamp("created_at")),
            "updatedAt", toLocal(rs.getTimestamp("updated_at"))
    );

    public ProviderRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> list(Integer status) {
        if (status == null) {
            return jdbc.query("SELECT * FROM zs_provider ORDER BY id DESC", MAPPER);
        }
        return jdbc.query("SELECT * FROM zs_provider WHERE status = ? ORDER BY id DESC", MAPPER, status);
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_provider WHERE id = ?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(String name, String shortName, String logoUrl, String contact, String remark, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_provider (name, short_name, logo_url, contact, remark, status) VALUES (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setString(1, name);
            ps.setString(2, shortName);
            ps.setString(3, logoUrl);
            ps.setString(4, contact);
            ps.setString(5, remark);
            ps.setInt(6, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int update(long id, String name, String shortName, String logoUrl, String contact, String remark, int status) {
        return jdbc.update(
                "UPDATE zs_provider SET name=?, short_name=?, logo_url=?, contact=?, remark=?, status=? WHERE id=?",
                name, shortName, logoUrl, contact, remark, status, id
        );
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_provider SET status=? WHERE id=?", status, id);
    }

    public boolean exists(long id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(1) FROM zs_provider WHERE id=?", Integer.class, id);
        return n != null && n > 0;
    }

    private static String nullToEmpty(String v) {
        return v == null ? "" : v;
    }

    private static LocalDateTime toLocal(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }
}
