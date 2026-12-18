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
public class FileRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("bizType", rs.getString("biz_type"));
        long bizId = rs.getLong("biz_id");
        m.put("bizId", rs.wasNull() ? null : bizId);
        m.put("fileName", rs.getString("file_name"));
        m.put("contentType", rs.getString("content_type"));
        m.put("sizeBytes", rs.getLong("size_bytes"));
        m.put("storage", rs.getString("storage"));
        m.put("ossPath", rs.getString("oss_path"));
        m.put("localPath", rs.getString("local_path"));
        m.put("sha256", rs.getString("sha256"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        return m;
    };

    public FileRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_file WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(String bizType, Long bizId, String fileName, String contentType,
                       long sizeBytes, String storage, String ossPath, String localPath, String sha256) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_file (biz_type, biz_id, file_name, content_type, size_bytes, storage, oss_path, local_path, sha256) "
                            + "VALUES (?,?,?,?,?,?,?,?,?)",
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
            ps.setString(6, storage);
            ps.setString(7, ossPath);
            ps.setString(8, localPath);
            ps.setString(9, sha256);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int updateBizId(long id, long bizId) {
        return jdbc.update("UPDATE zs_file SET biz_id=? WHERE id=?", bizId, id);
    }
}
