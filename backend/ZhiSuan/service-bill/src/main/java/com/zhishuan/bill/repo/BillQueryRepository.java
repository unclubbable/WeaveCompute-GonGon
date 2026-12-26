package com.zhishuan.bill.repo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * 账单只读查询/统计 SQL（usage、ledger、alerts、finance、key-summary）。
 * 筛选、分页、汇总全部在 SQL 中完成；字段别名统一为契约里的 camelCase。
 */
@Repository
public class BillQueryRepository {

    private final JdbcTemplate jdbc;

    public BillQueryRepository(JdbcTemplate billJdbcTemplate) {
        this.jdbc = billJdbcTemplate;
    }

    // ==================== usage ====================

    public List<Map<String, Object>> queryUsage(BillFilters.Usage f, long offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, api_key_id, model_catalog_id, model_code, channel_id, contract_id, "
                        + "prompt_tokens, completion_tokens, user_amount, upstream_amount, fee_amount, "
                        + "source, request_id, status, created_at FROM zs_model_usage");
        List<Object> args = new ArrayList<>();
        appendUsageWhere(f, sql, args);
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql.toString(), (rs, i) -> mapUsage(rs), args.toArray());
    }

    public Map<String, Object> summarizeUsage(BillFilters.Usage f) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS calls, "
                        + "COALESCE(SUM(prompt_tokens),0) AS promptTokens, "
                        + "COALESCE(SUM(completion_tokens),0) AS completionTokens, "
                        + "COALESCE(SUM(prompt_tokens + completion_tokens),0) AS totalTokens, "
                        + "COALESCE(SUM(user_amount),0) AS userAmount, "
                        + "COALESCE(SUM(upstream_amount),0) AS upstreamAmount, "
                        + "COALESCE(SUM(fee_amount),0) AS feeAmount "
                        + "FROM zs_model_usage");
        List<Object> args = new ArrayList<>();
        appendUsageWhere(f, sql, args);
        return jdbc.queryForMap(sql.toString(), args.toArray());
    }

    /** 内部 key-summary：按 api_key_id 聚合，只返回有调用的 key；不含成本/费用字段。 */
    public List<Map<String, Object>> summarizeUsageByKeyIds(List<Long> apiKeyIds) {
        if (apiKeyIds == null || apiKeyIds.isEmpty()) {
            return Collections.emptyList();
        }
        String sql = "SELECT api_key_id AS apiKeyId, COUNT(*) AS calls, "
                + "COALESCE(SUM(prompt_tokens),0) AS promptTokens, "
                + "COALESCE(SUM(completion_tokens),0) AS completionTokens, "
                + "COALESCE(SUM(prompt_tokens + completion_tokens),0) AS totalTokens, "
                + "COALESCE(SUM(user_amount),0) AS userAmount, "
                + "DATE_FORMAT(MAX(created_at), '%Y-%m-%d %H:%i:%s') AS lastUsedAt "
                + "FROM zs_model_usage WHERE api_key_id IN (" + marks(apiKeyIds.size()) + ") "
                + "GROUP BY api_key_id ORDER BY api_key_id ASC";
        return jdbc.query(sql, (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("apiKeyId", rs.getLong("apiKeyId"));
            m.put("calls", rs.getLong("calls"));
            m.put("promptTokens", rs.getLong("promptTokens"));
            m.put("completionTokens", rs.getLong("completionTokens"));
            m.put("totalTokens", rs.getLong("totalTokens"));
            m.put("userAmount", rs.getLong("userAmount"));
            m.put("lastUsedAt", rs.getString("lastUsedAt"));
            return m;
        }, apiKeyIds.toArray());
    }

    /** 用户维度的日趋势（仅本人）。 */
    public List<Map<String, Object>> usageDailyByUser(long userId, LocalDateTime fromTime, LocalDateTime toTime) {
        return jdbc.query(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS `date`, COUNT(*) AS calls, "
                        + "COALESCE(SUM(prompt_tokens),0) AS promptTokens, "
                        + "COALESCE(SUM(completion_tokens),0) AS completionTokens, "
                        + "COALESCE(SUM(prompt_tokens + completion_tokens),0) AS totalTokens, "
                        + "COALESCE(SUM(user_amount),0) AS userAmount "
                        + "FROM zs_model_usage WHERE user_id=? AND created_at>=? AND created_at<? "
                        + "GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d') ORDER BY `date` ASC",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("date", rs.getString("date"));
                    m.put("calls", rs.getLong("calls"));
                    m.put("promptTokens", rs.getLong("promptTokens"));
                    m.put("completionTokens", rs.getLong("completionTokens"));
                    m.put("totalTokens", rs.getLong("totalTokens"));
                    m.put("userAmount", rs.getLong("userAmount"));
                    return m;
                },
                userId, Timestamp.valueOf(fromTime), Timestamp.valueOf(toTime)
        );
    }

    /** 用户维度按模型汇总（仅本人），按 userAmount 降序取前 N。 */
    public List<Map<String, Object>> usageByModelForUser(long userId, LocalDateTime fromTime, LocalDateTime toTime,
                                                         int limit) {
        return jdbc.query(
                "SELECT model_catalog_id AS modelCatalogId, model_code AS modelCode, COUNT(*) AS calls, "
                        + "COALESCE(SUM(prompt_tokens + completion_tokens),0) AS totalTokens, "
                        + "COALESCE(SUM(user_amount),0) AS userAmount "
                        + "FROM zs_model_usage WHERE user_id=? AND created_at>=? AND created_at<? "
                        + "GROUP BY model_catalog_id, model_code "
                        + "ORDER BY userAmount DESC, model_code ASC LIMIT ?",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("modelCatalogId", nullableLong(rs, "modelCatalogId"));
                    m.put("modelCode", rs.getString("modelCode"));
                    m.put("calls", rs.getLong("calls"));
                    m.put("totalTokens", rs.getLong("totalTokens"));
                    m.put("userAmount", rs.getLong("userAmount"));
                    return m;
                },
                userId, Timestamp.valueOf(fromTime), Timestamp.valueOf(toTime), limit
        );
    }

    private static void appendUsageWhere(BillFilters.Usage f, StringBuilder sql, List<Object> args) {
        sql.append(" WHERE 1=1");
        appendUserScope(f.userId, f.qUserIds, "user_id", sql, args);
        if (f.apiKeyId != null) {
            sql.append(" AND api_key_id=?");
            args.add(f.apiKeyId);
        }
        if (f.modelCatalogId != null) {
            sql.append(" AND model_catalog_id=?");
            args.add(f.modelCatalogId);
        }
        if (f.modelCode != null) {
            sql.append(" AND model_code=?");
            args.add(f.modelCode);
        }
        if (f.source != null) {
            sql.append(" AND source=?");
            args.add(f.source);
        }
        if (f.usageId != null) {
            sql.append(" AND id=?");
            args.add(f.usageId);
        }
        appendTime("created_at", f.fromTime, f.toTime, sql, args);
    }

    // ==================== ledger ====================

    public List<Map<String, Object>> queryLedger(BillFilters.Ledger f, long offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT l.id, l.user_id, l.batch_id, l.change_amount, l.balance_after, l.biz_type, l.biz_id, "
                        + "l.remark, l.created_at, u.id AS usage_id "
                        + "FROM zs_ledger l "
                        + "LEFT JOIN zs_model_usage u ON l.biz_type='USAGE' AND u.request_id = l.biz_id");
        List<Object> args = new ArrayList<>();
        appendLedgerWhere(f, sql, args);
        sql.append(" ORDER BY l.created_at DESC, l.id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql.toString(), (rs, i) -> mapLedger(rs), args.toArray());
    }

    public Map<String, Object> summarizeLedger(BillFilters.Ledger f) {
        StringBuilder sql = new StringBuilder(
                "SELECT "
                        + "COALESCE(SUM(CASE WHEN l.change_amount >= 0 THEN l.change_amount ELSE 0 END),0) AS inCents, "
                        + "COALESCE(SUM(CASE WHEN l.change_amount < 0 THEN -l.change_amount ELSE 0 END),0) AS outCents, "
                        + "COALESCE(SUM(l.change_amount),0) AS netCents, "
                        + "COUNT(*) AS cnt "
                        + "FROM zs_ledger l");
        List<Object> args = new ArrayList<>();
        appendLedgerWhere(f, sql, args);
        return jdbc.queryForMap(sql.toString(), args.toArray());
    }

    /** 整张 zs_ledger 的 distinct biz_type 及全局 count（不随筛选改变）。 */
    public List<Map<String, Object>> ledgerBizTypes() {
        return jdbc.query(
                "SELECT biz_type AS `value`, COUNT(*) AS cnt FROM zs_ledger "
                        + "GROUP BY biz_type ORDER BY cnt DESC, biz_type ASC",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("value", rs.getString("value"));
                    m.put("count", rs.getLong("cnt"));
                    return m;
                }
        );
    }

    private static void appendLedgerWhere(BillFilters.Ledger f, StringBuilder sql, List<Object> args) {
        sql.append(" WHERE 1=1");
        appendUserScope(f.userId, f.qUserIds, "l.user_id", sql, args);
        if (f.bizType != null) {
            sql.append(" AND l.biz_type=?");
            args.add(f.bizType);
        }
        if ("IN".equals(f.direction)) {
            sql.append(" AND l.change_amount >= 0");
        } else if ("OUT".equals(f.direction)) {
            sql.append(" AND l.change_amount < 0");
        }
        if (f.minAmount != null) {
            sql.append(" AND ABS(l.change_amount) >= ?");
            args.add(f.minAmount);
        }
        if (f.maxAmount != null) {
            sql.append(" AND ABS(l.change_amount) <= ?");
            args.add(f.maxAmount);
        }
        appendTime("l.created_at", f.fromTime, f.toTime, sql, args);
    }

    // ==================== alerts ====================

    public List<Map<String, Object>> queryAlerts(BillFilters.Alert f, long offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT id, user_id, available_cents, threshold_cents, status, notify_status, remark, "
                        + "created_at, acked_at FROM zs_balance_alert");
        List<Object> args = new ArrayList<>();
        appendAlertWhere(f, true, sql, args);
        sql.append(" ORDER BY id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql.toString(), (rs, i) -> mapAlert(rs), args.toArray());
    }

    /** counts：按 q/userId/notifyStatus/from/to 过滤后、不含 status 的 0/1/all 计数。 */
    public Map<String, Object> countAlerts(BillFilters.Alert f) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS allCount, "
                        + "COALESCE(SUM(CASE WHEN status = 0 THEN 1 ELSE 0 END),0) AS openCount, "
                        + "COALESCE(SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END),0) AS ackedCount "
                        + "FROM zs_balance_alert");
        List<Object> args = new ArrayList<>();
        appendAlertWhere(f, false, sql, args);
        return jdbc.queryForMap(sql.toString(), args.toArray());
    }

    private static void appendAlertWhere(BillFilters.Alert f, boolean includeStatus, StringBuilder sql,
                                         List<Object> args) {
        sql.append(" WHERE 1=1");
        appendUserScope(f.userId, f.qUserIds, "user_id", sql, args);
        if (includeStatus && f.status != null) {
            sql.append(" AND status=?");
            args.add(f.status);
        }
        if (f.notifyStatus != null) {
            sql.append(" AND notify_status=?");
            args.add(f.notifyStatus);
        }
        appendTime("created_at", f.fromTime, f.toTime, sql, args);
    }

    /** 批量取多个用户当前可用余额（与钱包 sumAvailableCents 相同的规则），无批次记录的用户不在 map 中。 */
    public Map<Long, Long> availableByUsers(Collection<Long> userIds) {
        Map<Long, Long> out = new LinkedHashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return out;
        }
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(userIds));
        String sql = "SELECT user_id, COALESCE(SUM(remain_amount),0) AS avail FROM zs_balance_batch "
                + "WHERE status = 1 AND remain_amount > 0 "
                + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW()) "
                + "AND user_id IN (" + marks(ids.size()) + ") GROUP BY user_id";
        jdbc.query(sql, rs -> {
            out.put(rs.getLong("user_id"), rs.getLong("avail"));
        }, ids.toArray());
        return out;
    }

    // ==================== finance ====================

    public Map<String, Object> financeAggregate(LocalDateTime fromTime, LocalDateTime toTime, String source) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS calls, "
                        + "COALESCE(SUM(user_amount),0) AS revenueCents, "
                        + "COALESCE(SUM(upstream_amount),0) AS costCents, "
                        + "COALESCE(SUM(fee_amount),0) AS profitCents, "
                        + "COALESCE(SUM(prompt_tokens),0) AS promptTokens, "
                        + "COALESCE(SUM(completion_tokens),0) AS completionTokens, "
                        + "COALESCE(SUM(prompt_tokens + completion_tokens),0) AS totalTokens, "
                        + "COALESCE(SUM(CASE WHEN fee_amount < 0 THEN 1 ELSE 0 END),0) AS negativeProfitCalls, "
                        + "COALESCE(SUM(CASE WHEN status <> 1 THEN 1 ELSE 0 END),0) AS abnormalCalls "
                        + "FROM zs_model_usage WHERE created_at>=? AND created_at<?");
        List<Object> args = new ArrayList<>();
        args.add(Timestamp.valueOf(fromTime));
        args.add(Timestamp.valueOf(toTime));
        if (source != null) {
            sql.append(" AND source=?");
            args.add(source);
        }
        return jdbc.queryForMap(sql.toString(), args.toArray());
    }

    public List<Map<String, Object>> financeDaily(LocalDateTime fromTime, LocalDateTime toTime, String source) {
        StringBuilder sql = new StringBuilder(
                "SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS `date`, COUNT(*) AS calls, "
                        + "COALESCE(SUM(user_amount),0) AS revenueCents, "
                        + "COALESCE(SUM(upstream_amount),0) AS costCents, "
                        + "COALESCE(SUM(fee_amount),0) AS profitCents "
                        + "FROM zs_model_usage WHERE created_at>=? AND created_at<?");
        List<Object> args = new ArrayList<>();
        args.add(Timestamp.valueOf(fromTime));
        args.add(Timestamp.valueOf(toTime));
        if (source != null) {
            sql.append(" AND source=?");
            args.add(source);
        }
        sql.append(" GROUP BY DATE_FORMAT(created_at, '%Y-%m-%d') ORDER BY `date` ASC");
        return jdbc.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", rs.getString("date"));
            m.put("calls", rs.getLong("calls"));
            m.put("revenueCents", rs.getLong("revenueCents"));
            m.put("costCents", rs.getLong("costCents"));
            m.put("profitCents", rs.getLong("profitCents"));
            return m;
        }, args.toArray());
    }

    public List<Map<String, Object>> financeBySource(LocalDateTime fromTime, LocalDateTime toTime, String source) {
        StringBuilder sql = new StringBuilder(
                "SELECT source, COUNT(*) AS calls, "
                        + "COALESCE(SUM(user_amount),0) AS revenueCents, "
                        + "COALESCE(SUM(upstream_amount),0) AS costCents, "
                        + "COALESCE(SUM(fee_amount),0) AS profitCents "
                        + "FROM zs_model_usage WHERE created_at>=? AND created_at<?");
        List<Object> args = new ArrayList<>();
        args.add(Timestamp.valueOf(fromTime));
        args.add(Timestamp.valueOf(toTime));
        if (source != null) {
            sql.append(" AND source=?");
            args.add(source);
        }
        sql.append(" GROUP BY source ORDER BY source ASC");
        return jdbc.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("source", rs.getString("source"));
            m.put("calls", rs.getLong("calls"));
            m.put("revenueCents", rs.getLong("revenueCents"));
            m.put("costCents", rs.getLong("costCents"));
            m.put("profitCents", rs.getLong("profitCents"));
            return m;
        }, args.toArray());
    }

    /** 当前 source/时间范围内按 revenueCents 降序取前 10（并列按 modelCode）。 */
    public List<Map<String, Object>> financeTopModels(LocalDateTime fromTime, LocalDateTime toTime, String source) {
        StringBuilder sql = new StringBuilder(
                "SELECT model_catalog_id AS modelCatalogId, model_code AS modelCode, COUNT(*) AS calls, "
                        + "COALESCE(SUM(user_amount),0) AS revenueCents, "
                        + "COALESCE(SUM(upstream_amount),0) AS costCents, "
                        + "COALESCE(SUM(fee_amount),0) AS profitCents "
                        + "FROM zs_model_usage WHERE created_at>=? AND created_at<?");
        List<Object> args = new ArrayList<>();
        args.add(Timestamp.valueOf(fromTime));
        args.add(Timestamp.valueOf(toTime));
        if (source != null) {
            sql.append(" AND source=?");
            args.add(source);
        }
        sql.append(" GROUP BY model_catalog_id, model_code "
                + "ORDER BY SUM(user_amount) DESC, model_code ASC LIMIT 10");
        return jdbc.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("modelCatalogId", nullableLong(rs, "modelCatalogId"));
            m.put("modelCode", rs.getString("modelCode"));
            m.put("calls", rs.getLong("calls"));
            m.put("revenueCents", rs.getLong("revenueCents"));
            m.put("costCents", rs.getLong("costCents"));
            m.put("profitCents", rs.getLong("profitCents"));
            return m;
        }, args.toArray());
    }

    /** 全库 status=0 预警数（不随筛选变）。 */
    public long countPendingAlerts() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM zs_balance_alert WHERE status=0", Long.class);
        return n == null ? 0L : n;
    }

    /** 全库当前可用批次余额合计（与钱包同规则）。 */
    public long sumAllAvailableCents() {
        Long sum = jdbc.queryForObject(
                "SELECT COALESCE(SUM(remain_amount),0) FROM zs_balance_batch "
                        + "WHERE status = 1 AND remain_amount > 0 "
                        + "AND (is_permanent = 1 OR expire_at IS NULL OR expire_at > NOW())",
                Long.class
        );
        return sum == null ? 0L : sum;
    }

    // ==================== shared helpers ====================

    private static void appendUserScope(Long userId, List<Long> qUserIds, String column, StringBuilder sql,
                                        List<Object> args) {
        if (userId != null) {
            sql.append(" AND ").append(column).append("=?");
            args.add(userId);
        }
        if (qUserIds != null) {
            if (qUserIds.isEmpty()) {
                sql.append(" AND 1=0");
            } else {
                sql.append(" AND ").append(column).append(" IN (").append(marks(qUserIds.size())).append(")");
                args.addAll(qUserIds);
            }
        }
    }

    private static void appendTime(String column, LocalDateTime fromTime, LocalDateTime toTime, StringBuilder sql,
                                   List<Object> args) {
        if (fromTime != null) {
            sql.append(" AND ").append(column).append(" >= ?");
            args.add(Timestamp.valueOf(fromTime));
        }
        if (toTime != null) {
            sql.append(" AND ").append(column).append(" < ?");
            args.add(Timestamp.valueOf(toTime));
        }
    }

    private static String marks(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        return sb.toString();
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long v = rs.getLong(column);
        return rs.wasNull() ? null : v;
    }

    private static Map<String, Object> mapUsage(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("apiKeyId", nullableLong(rs, "api_key_id"));
        m.put("modelCatalogId", nullableLong(rs, "model_catalog_id"));
        m.put("modelCode", rs.getString("model_code"));
        m.put("channelId", nullableLong(rs, "channel_id"));
        m.put("contractId", nullableLong(rs, "contract_id"));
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

    private static Map<String, Object> mapLedger(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getLong("id"));
        m.put("userId", rs.getLong("user_id"));
        m.put("batchId", nullableLong(rs, "batch_id"));
        m.put("changeAmount", rs.getLong("change_amount"));
        m.put("balanceAfter", rs.getLong("balance_after"));
        m.put("bizType", rs.getString("biz_type"));
        m.put("bizId", rs.getString("biz_id"));
        m.put("remark", rs.getString("remark"));
        m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
        m.put("usageId", nullableLong(rs, "usage_id"));
        return m;
    }

    private static Map<String, Object> mapAlert(ResultSet rs) throws SQLException {
        Map<String, Object> m = new LinkedHashMap<>();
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
    }
}
