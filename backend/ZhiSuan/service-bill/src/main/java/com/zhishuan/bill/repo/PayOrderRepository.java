package com.zhishuan.bill.repo;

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
public class PayOrderRepository {

    public static final int STATUS_PENDING = 0;
    public static final int STATUS_PAID = 1;
    public static final int STATUS_CLOSED = 2;

    private final JdbcTemplate jdbc;

    private static final RowMapper<Map<String, Object>> MAPPER = (rs, i) -> {
        Map<String, Object> m = new HashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("amount", rs.getLong("amount"));
        m.put("channel", rs.getString("channel"));
        m.put("status", rs.getInt("status"));
        m.put("outTradeNo", rs.getString("out_trade_no"));
        long batchId = rs.getLong("paid_batch_id");
        m.put("paidBatchId", rs.wasNull() ? null : batchId);
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("updatedAt", rs.getTimestamp("updated_at").toLocalDateTime());
        return m;
    };

    public PayOrderRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    public long insert(long userId, long amountCents, String channel, String outTradeNo) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO zs_pay_order (user_id, amount, channel, status, out_trade_no) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
            );
            ps.setLong(1, userId);
            ps.setLong(2, amountCents);
            ps.setString(3, channel);
            ps.setInt(4, STATUS_PENDING);
            ps.setString(5, outTradeNo);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("insert pay_order 未返回主键");
        }
        return key.longValue();
    }

    public Map<String, Object> findByOutTradeNo(String outTradeNo) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_pay_order WHERE out_trade_no=?", MAPPER, outTradeNo
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> findByOutTradeNoForUpdate(String outTradeNo) {
        List<Map<String, Object>> list = jdbc.query(
                "SELECT * FROM zs_pay_order WHERE out_trade_no=? FOR UPDATE", MAPPER, outTradeNo
        );
        return list.isEmpty() ? null : list.get(0);
    }

    public Map<String, Object> findById(long id) {
        List<Map<String, Object>> list = jdbc.query("SELECT * FROM zs_pay_order WHERE id=?", MAPPER, id);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 仅待支付 → 成功；返回是否本请求抢到更新。 */
    public boolean markPaid(long id, long paidBatchId) {
        int n = jdbc.update(
                "UPDATE zs_pay_order SET status=?, paid_batch_id=?, updated_at=NOW() "
                        + "WHERE id=? AND status=?",
                STATUS_PAID, paidBatchId, id, STATUS_PENDING
        );
        return n == 1;
    }
}
