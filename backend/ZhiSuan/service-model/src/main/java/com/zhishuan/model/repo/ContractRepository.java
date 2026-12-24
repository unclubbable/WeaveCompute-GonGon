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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ContractRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("providerId", rs.getLong("provider_id"));
        m.put("title", rs.getString("title"));
        m.put("versionNo", rs.getString("version_no"));
        m.put("costIn", rs.getLong("cost_in"));
        m.put("costOut", rs.getLong("cost_out"));
        long fileId = rs.getLong("file_id");
        m.put("fileId", rs.wasNull() ? null : fileId);
        Timestamp start = rs.getTimestamp("start_at");
        Timestamp end = rs.getTimestamp("end_at");
        m.put("startAt", start == null ? null : start.toLocalDateTime());
        m.put("endAt", end == null ? null : end.toLocalDateTime());
        m.put("status", rs.getInt("status"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public ContractRepository(JdbcTemplate modelJdbcTemplate) {
        this.jdbc = modelJdbcTemplate;
    }

    public List<Map<String, Object>> listByProvider(Long providerId) {
        if (providerId == null) {
            return jdbc.query("SELECT * FROM zs_contract ORDER BY id DESC", MAPPER);
        }
        return jdbc.query("SELECT * FROM zs_contract WHERE provider_id=? ORDER BY id DESC", MAPPER, providerId);
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_contract WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 该厂商当前生效合同（一期按「一厂商一生效合同」取最新一条）。 */
    public Map<String, Object> findActiveByProvider(long providerId) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_contract WHERE provider_id=? AND status=1 ORDER BY id DESC LIMIT 1",
                MAPPER,
                providerId
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long providerId, String title, String versionNo, long costIn, long costOut,
                       Long fileId, LocalDateTime startAt, LocalDateTime endAt, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_contract (provider_id, title, version_no, cost_in, cost_out, file_id, start_at, end_at, status) "
                            + "VALUES (?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, providerId);
            ps.setString(2, title);
            ps.setString(3, versionNo);
            ps.setLong(4, costIn);
            ps.setLong(5, costOut);
            if (fileId == null) {
                ps.setObject(6, null);
            } else {
                ps.setLong(6, fileId);
            }
            ps.setTimestamp(7, startAt == null ? null : Timestamp.valueOf(startAt));
            ps.setTimestamp(8, endAt == null ? null : Timestamp.valueOf(endAt));
            ps.setInt(9, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public int update(long id, String title, String versionNo, long costIn, long costOut,
                      Long fileId, LocalDateTime startAt, LocalDateTime endAt, int status) {
        return jdbc.update(
                "UPDATE zs_contract SET title=?, version_no=?, cost_in=?, cost_out=?, file_id=?, start_at=?, end_at=?, status=? WHERE id=?",
                title, versionNo, costIn, costOut, fileId,
                startAt == null ? null : Timestamp.valueOf(startAt),
                endAt == null ? null : Timestamp.valueOf(endAt),
                status, id
        );
    }

    public int updateStatus(long id, int status) {
        return jdbc.update("UPDATE zs_contract SET status=? WHERE id=?", status, id);
    }

    public int bindFile(long id, long fileId) {
        return jdbc.update("UPDATE zs_contract SET file_id=? WHERE id=?", fileId, id);
    }
}
