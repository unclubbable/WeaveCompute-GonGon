package com.zhishuan.user.repo;

import org.springframework.beans.factory.annotation.Qualifier;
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
public class BillRepository {

    /** 注册赠金：6 元 = 600 分 */
    public static final long REGISTER_GIFT_CENTS = 600L;

    private final JdbcTemplate billJdbcTemplate;

    public BillRepository(@Qualifier("billJdbcTemplate") JdbcTemplate billJdbcTemplate) {
        this.billJdbcTemplate = billJdbcTemplate;
    }

    public void insertRegisterGift(long userId) {
        billJdbcTemplate.update(
                "INSERT INTO zs_balance_batch "
                        + "(user_id, source_type, original_amount, remain_amount, is_permanent, expire_at, remark, status) "
                        + "VALUES (?, 'REGISTER_GIFT', ?, ?, 1, NULL, '注册赠送', 1)",
                userId,
                REGISTER_GIFT_CENTS,
                REGISTER_GIFT_CENTS
        );
        billJdbcTemplate.update(
                "INSERT INTO zs_ledger "
                        + "(user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark) "
                        + "VALUES (?, NULL, ?, ?, 'REGISTER_GIFT', ?, '注册赠送')",
                userId,
                REGISTER_GIFT_CENTS,
                REGISTER_GIFT_CENTS,
                String.valueOf(userId)
        );
    }

    public long sumAvailableCents(long userId) {
        Long sum = billJdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(remain_amount), 0) FROM zs_balance_batch "
                        + "WHERE user_id = ? AND status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW())",
                Long.class,
                userId
        );
        return sum == null ? 0L : sum;
    }

    public Map<Long, Long> sumAvailableCentsByUserIds(List<Long> userIds) {
        Map<Long, Long> map = new HashMap<Long, Long>();
        if (userIds == null || userIds.isEmpty()) {
            return map;
        }
        for (Long id : userIds) {
            map.put(id, 0L);
        }
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < userIds.size(); i++) {
            if (i > 0) {
                in.append(',');
            }
            in.append('?');
        }
        Object[] args = userIds.toArray();
        List<Map<String, Object>> rows = billJdbcTemplate.queryForList(
                "SELECT user_id, COALESCE(SUM(remain_amount), 0) AS avail FROM zs_balance_batch "
                        + "WHERE user_id IN (" + in + ") AND status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW()) "
                        + "GROUP BY user_id",
                args
        );
        for (Map<String, Object> row : rows) {
            Number userId = (Number) row.get("user_id");
            Number avail = (Number) row.get("avail");
            if (userId != null) {
                map.put(userId.longValue(), avail == null ? 0L : avail.longValue());
            }
        }
        return map;
    }

    public long insertAdminGrant(long userId, long amountCents, boolean permanent, LocalDateTime expireAt, String remark) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        billJdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO zs_balance_batch "
                            + "(user_id, source_type, original_amount, remain_amount, is_permanent, expire_at, remark, status) "
                            + "VALUES (?, 'ADMIN_GRANT', ?, ?, ?, ?, ?, 1)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setLong(2, amountCents);
            ps.setLong(3, amountCents);
            ps.setInt(4, permanent ? 1 : 0);
            if (permanent || expireAt == null) {
                ps.setTimestamp(5, null);
            } else {
                ps.setTimestamp(5, Timestamp.valueOf(expireAt));
            }
            ps.setString(6, remark);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert zs_balance_batch 未返回主键");
        }
        long batchId = key.longValue();
        long after = sumAvailableCents(userId);
        billJdbcTemplate.update(
                "INSERT INTO zs_ledger "
                        + "(user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark) "
                        + "VALUES (?, ?, ?, ?, 'ADMIN_GRANT', ?, ?)",
                userId,
                batchId,
                amountCents,
                after,
                String.valueOf(batchId),
                remark
        );
        return batchId;
    }

    /**
     * 从可用批次扣减（先快过期，后永久）。返回变动后可用余额。
     */
    public long deductAvailable(long userId, long amountCents, String remark) {
        List<Map<String, Object>> batches = billJdbcTemplate.queryForList(
                "SELECT id, remain_amount FROM zs_balance_batch "
                        + "WHERE user_id = ? AND status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW()) "
                        + "ORDER BY CASE WHEN is_permanent = 1 THEN 1 ELSE 0 END ASC, "
                        + "expire_at IS NULL ASC, expire_at ASC, id ASC",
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
            int updated = billJdbcTemplate.update(
                    "UPDATE zs_balance_batch SET remain_amount = remain_amount - ? WHERE id = ? AND remain_amount >= ?",
                    take,
                    batchId,
                    take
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
        billJdbcTemplate.update(
                "INSERT INTO zs_ledger "
                        + "(user_id, batch_id, change_amount, balance_after, biz_type, biz_id, remark) "
                        + "VALUES (?, ?, ?, ?, 'ADMIN_DEDUCT', ?, ?)",
                userId,
                firstBatchId,
                -amountCents,
                after,
                String.valueOf(userId),
                remark
        );
        return after;
    }
}
