package com.zhishuan.bill.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class AlertRepository {

    public static final int STATUS_OPEN = 0;
    public static final int STATUS_ACKED = 1;
    public static final int NOTIFY_PENDING = 0;
    public static final int NOTIFY_SENT = 1;
    public static final int NOTIFY_SKIPPED = 2;

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("availableCents", rs.getLong("available_cents"));
        m.put("thresholdCents", rs.getLong("threshold_cents"));
        m.put("status", rs.getInt("status"));
        m.put("notifyStatus", rs.getInt("notify_status"));
        m.put("remark", rs.getString("remark"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        Timestamp acked = rs.getTimestamp("acked_at");
        m.put("ackedAt", acked == null ? null : acked.toLocalDateTime());
        return m;
    };

    public AlertRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    public boolean hasOpen(long userId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(1) FROM zs_balance_alert WHERE user_id=? AND status=?",
                Integer.class, userId, STATUS_OPEN
        );
        return n != null && n > 0;
    }

    public long insert(long userId, long availableCents, long thresholdCents, int notifyStatus, String remark) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_balance_alert "
                            + "(user_id, available_cents, threshold_cents, status, notify_status, remark) "
                            + "VALUES (?,?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setLong(2, availableCents);
            ps.setLong(3, thresholdCents);
            ps.setInt(4, STATUS_OPEN);
            ps.setInt(5, notifyStatus);
            ps.setString(6, remark);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert alert 未返回主键");
        }
        return key.longValue();
    }

    public int updateNotifyStatus(long id, int notifyStatus) {
        return jdbc.update("UPDATE zs_balance_alert SET notify_status=? WHERE id=?", notifyStatus, id);
    }

    public int ack(long id) {
        return jdbc.update(
                "UPDATE zs_balance_alert SET status=?, acked_at=NOW() WHERE id=? AND status=?",
                STATUS_ACKED, id, STATUS_OPEN
        );
    }

    public int autoAckOpen(long userId, String remark) {
        return jdbc.update(
                "UPDATE zs_balance_alert SET status=?, acked_at=NOW(), remark=CONCAT(IFNULL(remark,''), ?) "
                        + "WHERE user_id=? AND status=?",
                STATUS_ACKED, remark, userId, STATUS_OPEN
        );
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_balance_alert WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<Map<String, Object>> listAdmin(Long userId, Integer status, int limit) {
        StringBuilder sql = new StringBuilder("SELECT * FROM zs_balance_alert WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (userId != null) {
            sql.append(" AND user_id=?");
            args.add(userId);
        }
        if (status != null) {
            sql.append(" AND status=?");
            args.add(status);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(Math.max(1, Math.min(limit, 200)));
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    public List<Map<String, Object>> listMine(long userId, int limit) {
        return jdbc.query(
                "SELECT * FROM zs_balance_alert WHERE user_id=? ORDER BY id DESC LIMIT ?",
                MAPPER, userId, Math.max(1, Math.min(limit, 50))
        );
    }
}
