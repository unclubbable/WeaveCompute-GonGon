package com.zhishuan.bill.repo;

import org.springframework.jdbc.core.JdbcTemplate;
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
public class WalletRepository {

    private final JdbcTemplate jdbc;

    public WalletRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    public long sumAvailableCents(long userId) {
        Long sum = jdbc.queryForObject(
                "SELECT COALESCE(SUM(remain_amount), 0) FROM zs_balance_batch "
                        + "WHERE user_id = ? AND status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW())",
                Long.class, userId
        );
        return sum == null ? 0L : sum;
    }

    public List<Map<String, Object>> listBatches(long userId) {
        return jdbc.query(
                "SELECT id, user_id, source_type, original_amount, remain_amount, is_permanent, expire_at, remark, status, created_at, updated_at "
                        + "FROM zs_balance_batch WHERE user_id=? ORDER BY id DESC",
                (rs, i) -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("userId", rs.getLong("user_id"));
                    m.put("sourceType", rs.getString("source_type"));
                    m.put("originalAmount", rs.getLong("original_amount"));
                    m.put("remainAmount", rs.getLong("remain_amount"));
                    m.put("permanent", rs.getInt("is_permanent") == 1);
                    Timestamp exp = rs.getTimestamp("expire_at");
                    m.put("expireAt", exp == null ? null : exp.toLocalDateTime());
                    m.put("remark", rs.getString("remark"));
                    m.put("status", rs.getInt("status"));
                    m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
                    m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
                    return m;
                },
                userId
        );
    }

    public long insertBatch(long userId, String sourceType, long amountCents, boolean permanent,
                            LocalDateTime expireAt, String remark) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_balance_batch "
                            + "(user_id, source_type, original_amount, remain_amount, is_permanent, expire_at, remark, status) "
                            + "VALUES (?,?,?,?,?,?,?,1)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setString(2, sourceType);
            ps.setLong(3, amountCents);
            ps.setLong(4, amountCents);
            ps.setInt(5, permanent ? 1 : 0);
            if (permanent || expireAt == null) {
                ps.setTimestamp(6, null);
            } else {
                ps.setTimestamp(6, Timestamp.valueOf(expireAt));
            }
            ps.setString(7, remark);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert batch 未返回主键");
        }
        return key.longValue();
    }

    public void insertLedger(long userId, Long batchId, long changeAmount, long balanceAfter,
                             String bizType, String bizId, String remark) {
        jdbc.update(
                "INSERT INTO zs_ledger (user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark) "
                        + "VALUES (?,?,?,?,?,?,?)",
                userId, batchId, changeAmount, balanceAfter, bizType, bizId, remark
        );
    }

    public List<Map<String, Object>> listLedger(long userId, int limit) {
        return jdbc.query(
                "SELECT id, user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark, created_at "
                        + "FROM zs_ledger WHERE user_id=? ORDER BY id DESC LIMIT ?",
                (rs, i) -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("userId", rs.getLong("user_id"));
                    long batchId = rs.getLong("batch_id");
                    m.put("batchId", rs.wasNull() ? null : batchId);
                    m.put("changeAmount", rs.getLong("change_amount"));
                    m.put("balanceAfter", rs.getLong("balance_after"));
                    m.put("bizType", rs.getString("biz_type"));
                    m.put("bizId", rs.getString("biz_id"));
                    m.put("remark", rs.getString("remark"));
                    m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
                    return m;
                },
                userId, Math.max(1, Math.min(limit, 200))
        );
    }

    public List<Map<String, Object>> listLedgerAdmin(Long userId, int limit) {
        if (userId == null) {
            return jdbc.query(
                    "SELECT id, user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark, created_at "
                            + "FROM zs_ledger ORDER BY id DESC LIMIT ?",
                    (rs, i) -> mapLedger(rs), Math.max(1, Math.min(limit, 200))
            );
        }
        return listLedger(userId, limit);
    }

    /**
     * 从可用批次扣减（先快过期，后永久）。返回变动后可用余额。
     */
    public long deductAvailable(long userId, long amountCents, String bizType, String bizId, String remark) {
        List<Map<String, Object>> batches = jdbc.queryForList(
                "SELECT id, remain_amount FROM zs_balance_batch "
                        + "WHERE user_id = ? AND status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW()) "
                        + "ORDER BY CASE WHEN is_permanent = 1 THEN 1 ELSE 0 END ASC, "
                        + "expire_at IS NULL ASC, expire_at ASC, id ASC FOR UPDATE",
                userId
        );
        long need = amountCents;
        Long firstBatchId = null;
        for (Map<String, Object> batch : batches) {
            if (need <= 0) {
                break;
            }
            long batchId = ((Number) batch.get("id")).longValue();
            long remain = ((Number) batch.get("remain_amount")).longValue();
            long take = Math.min(remain, need);
            int updated = jdbc.update(
                    "UPDATE zs_balance_batch SET remain_amount = remain_amount - ? WHERE id = ? AND remain_amount >= ?",
                    take, batchId, take
            );
            if (updated != 1) {
                throw new IllegalStateException("余额不足");
            }
            need -= take;
            if (firstBatchId == null) {
                firstBatchId = batchId;
            }
        }
        if (need > 0) {
            throw new IllegalStateException("余额不足");
        }
        long after = sumAvailableCents(userId);
        insertLedger(userId, firstBatchId, -amountCents, after, bizType, bizId, remark);
        return after;
    }

    private static Map<String, Object> mapLedger(java.sql.ResultSet rs) throws java.sql.SQLException {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        long batchId = rs.getLong("batch_id");
        m.put("batchId", rs.wasNull() ? null : batchId);
        m.put("changeAmount", rs.getLong("change_amount"));
        m.put("balanceAfter", rs.getLong("balance_after"));
        m.put("bizType", rs.getString("biz_type"));
        m.put("bizId", rs.getString("biz_id"));
        m.put("remark", rs.getString("remark"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        return m;
    }
}
