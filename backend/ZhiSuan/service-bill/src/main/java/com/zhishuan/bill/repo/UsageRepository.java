package com.zhishuan.bill.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class UsageRepository {

    private final JdbcTemplate jdbc;

    public UsageRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    public Map<String, Object> findByRequestId(String requestId) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_model_usage WHERE request_id=?",
                (rs, i) -> mapRow(rs),
                requestId
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public long insert(long userId, Long apiKeyId, Long modelCatalogId, String modelCode,
                       Long channelId, Long contractId, int promptTokens, int completionTokens,
                       long userAmount, long upstreamAmount, long feeAmount,
                       String source, String requestId, int status) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_model_usage ("
                            + "user_id, api_key_id, model_catalog_id, model_code, channel_id, contract_id, "
                            + "prompt_tokens, completion_tokens, user_amount, upstream_amount, fee_amount, "
                            + "source, request_id, status"
                            + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            setLongOrNull(ps, 2, apiKeyId);
            setLongOrNull(ps, 3, modelCatalogId);
            ps.setString(4, modelCode);
            setLongOrNull(ps, 5, channelId);
            setLongOrNull(ps, 6, contractId);
            ps.setInt(7, promptTokens);
            ps.setInt(8, completionTokens);
            ps.setLong(9, userAmount);
            ps.setLong(10, upstreamAmount);
            ps.setLong(11, feeAmount);
            ps.setString(12, source);
            ps.setString(13, requestId);
            ps.setInt(14, status);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? 0L : key.longValue();
    }

    public List<Map<String, Object>> listByUser(long userId, int limit) {
        return jdbc.query(
                "SELECT * FROM zs_model_usage WHERE user_id=? ORDER BY id DESC LIMIT ?",
                (rs, i) -> mapRow(rs),
                userId, Math.max(1, Math.min(limit, 200))
        );
    }

    public List<Map<String, Object>> listAdmin(Long userId, int limit) {
        if (userId == null) {
            return jdbc.query(
                    "SELECT * FROM zs_model_usage ORDER BY id DESC LIMIT ?",
                    (rs, i) -> mapRow(rs),
                    Math.max(1, Math.min(limit, 200))
            );
        }
        return listByUser(userId, limit);
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_model_usage WHERE id=?",
                (rs, i) -> mapRow(rs),
                id
        );
        return list.isEmpty() ? null : list.get(0);
    }

    private static void setLongOrNull(PreparedStatement ps, int idx, Long v) throws java.sql.SQLException {
        if (v == null) {
            ps.setObject(idx, null);
        } else {
            ps.setLong(idx, v);
        }
    }

    private static Map<String, Object> mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        long apiKeyId = rs.getLong("api_key_id");
        m.put("apiKeyId", rs.wasNull() ? null : apiKeyId);
        long catalogId = rs.getLong("model_catalog_id");
        m.put("modelCatalogId", rs.wasNull() ? null : catalogId);
        m.put("modelCode", rs.getString("model_code"));
        long channelId = rs.getLong("channel_id");
        m.put("channelId", rs.wasNull() ? null : channelId);
        long contractId = rs.getLong("contract_id");
        m.put("contractId", rs.wasNull() ? null : contractId);
        m.put("promptTokens", rs.getInt("prompt_tokens"));
        m.put("completionTokens", rs.getInt("completion_tokens"));
        m.put("userAmount", rs.getLong("user_amount"));
        m.put("upstreamAmount", rs.getLong("upstream_amount"));
        m.put("feeAmount", rs.getLong("fee_amount"));
        m.put("source", rs.getString("source"));
        m.put("requestId", rs.getString("request_id"));
        m.put("status", rs.getInt("status"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        return m;
    }
}
