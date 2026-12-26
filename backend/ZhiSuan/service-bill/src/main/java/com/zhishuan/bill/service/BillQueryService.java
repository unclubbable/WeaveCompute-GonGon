package com.zhishuan.bill.service;

import com.zhishuan.bill.repo.BillFilters;
import com.zhishuan.bill.repo.BillQueryRepository;
import com.zhishuan.bill.repo.UserAuthRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 管理端/用户端/内部账单只读查询：参数校验、分页、全量统计与字段拼装。
 * 所有数据筛选与聚合都在 SQL 中完成（见 {@link BillQueryRepository}）。
 */
@Service
public class BillQueryService {

    private static final List<String> SOURCES = Arrays.asList("API", "CHAT");

    private final BillQueryRepository queryRepository;
    private final UserAuthRepository userAuthRepository;
    private final AlertService alertService;

    public BillQueryService(BillQueryRepository queryRepository,
                            UserAuthRepository userAuthRepository,
                            AlertService alertService) {
        this.queryRepository = queryRepository;
        this.userAuthRepository = userAuthRepository;
        this.alertService = alertService;
    }

    // ==================== admin usage ====================

    public Map<String, Object> adminUsageQuery(Long userId, String q, Long apiKeyId, String source,
                                               Long modelCatalogId, String modelCode, Long usageId,
                                               String from, String to, Integer page, Integer pageSize) {
        BillFilters.Usage f = buildUsageFilter(userId, q, apiKeyId, source, modelCatalogId, modelCode,
                usageId, from, to);
        return usagePage(f, normalizePage(page), normalizePageSize(pageSize), true);
    }

    public Map<String, Object> mineUsageQuery(long userId, String from, String to, String source,
                                              Long apiKeyId, Long modelCatalogId, String modelCode,
                                              Integer page, Integer pageSize) {
        BillFilters.Usage f = buildUsageFilter(userId, null, apiKeyId, source, modelCatalogId, modelCode,
                null, from, to);
        return usagePage(f, normalizePage(page), normalizePageSize(pageSize), false);
    }

    private BillFilters.Usage buildUsageFilter(Long userId, String q, Long apiKeyId, String source,
                                               Long modelCatalogId, String modelCode, Long usageId,
                                               String from, String to) {
        BillFilters.Usage f = new BillFilters.Usage();
        f.userId = userId;
        f.qUserIds = resolveQUserIds(q);
        f.apiKeyId = apiKeyId;
        f.modelCatalogId = modelCatalogId;
        f.modelCode = trimToNull(modelCode);
        f.source = normalizeSource(source);
        f.usageId = usageId;
        LocalDate[] range = parseOptionalRange(from, to);
        f.fromTime = range[0] == null ? null : range[0].atStartOfDay();
        f.toTime = range[1] == null ? null : range[1].plusDays(1).atStartOfDay();
        return f;
    }

    private Map<String, Object> usagePage(BillFilters.Usage f, int page, int pageSize, boolean admin) {
        Map<String, Object> raw = queryRepository.summarizeUsage(f);
        long calls = longOf(raw, "calls");
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("calls", calls);
        summary.put("promptTokens", longOf(raw, "promptTokens"));
        summary.put("completionTokens", longOf(raw, "completionTokens"));
        summary.put("totalTokens", longOf(raw, "totalTokens"));
        summary.put("userAmount", longOf(raw, "userAmount"));
        if (admin) {
            summary.put("upstreamAmount", longOf(raw, "upstreamAmount"));
            summary.put("feeAmount", longOf(raw, "feeAmount"));
        }

        List<Map<String, Object>> rows = queryRepository.queryUsage(f, offset(page, pageSize), pageSize);
        List<Map<String, Object>> items;
        if (admin) {
            items = enrichNicknames(rows);
        } else {
            items = new ArrayList<>(rows.size());
            for (Map<String, Object> row : rows) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", row.get("id"));
                item.put("apiKeyId", row.get("apiKeyId"));
                item.put("modelCatalogId", row.get("modelCatalogId"));
                item.put("modelCode", row.get("modelCode"));
                item.put("promptTokens", row.get("promptTokens"));
                item.put("completionTokens", row.get("completionTokens"));
                item.put("userAmount", row.get("userAmount"));
                item.put("source", row.get("source"));
                item.put("status", row.get("status"));
                item.put("createdAt", row.get("createdAt"));
                items.add(item);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", calls);
        out.put("page", page);
        out.put("pageSize", pageSize);
        out.put("summary", summary);
        return out;
    }

    // ==================== user usage overview ====================

    public Map<String, Object> mineUsageOverview(long userId, String from, String to) {
        LocalDate[] range = resolveOverviewRange(from, to);
        LocalDate fromDate = range[0];
        LocalDate toDate = range[1];
        LocalDateTime fromTime = fromDate.atStartOfDay();
        LocalDateTime toTime = toDate.plusDays(1).atStartOfDay();

        BillFilters.Usage f = new BillFilters.Usage();
        f.userId = userId;
        f.fromTime = fromTime;
        f.toTime = toTime;
        Map<String, Object> raw = queryRepository.summarizeUsage(f);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("calls", longOf(raw, "calls"));
        summary.put("promptTokens", longOf(raw, "promptTokens"));
        summary.put("completionTokens", longOf(raw, "completionTokens"));
        summary.put("totalTokens", longOf(raw, "totalTokens"));
        summary.put("userAmount", longOf(raw, "userAmount"));

        Map<String, Map<String, Object>> byDate = new HashMap<>();
        for (Map<String, Object> row : queryRepository.usageDailyByUser(userId, fromTime, toTime)) {
            byDate.put(String.valueOf(row.get("date")), row);
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        for (LocalDate d = fromDate; !d.isAfter(toDate); d = d.plusDays(1)) {
            String key = d.toString();
            Map<String, Object> row = byDate.get(key);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", key);
            item.put("calls", row == null ? 0L : longOf(row, "calls"));
            item.put("promptTokens", row == null ? 0L : longOf(row, "promptTokens"));
            item.put("completionTokens", row == null ? 0L : longOf(row, "completionTokens"));
            item.put("totalTokens", row == null ? 0L : longOf(row, "totalTokens"));
            item.put("userAmount", row == null ? 0L : longOf(row, "userAmount"));
            daily.add(item);
        }

        List<Map<String, Object>> byModel = new ArrayList<>();
        for (Map<String, Object> row : queryRepository.usageByModelForUser(userId, fromTime, toTime, 8)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("modelCatalogId", row.get("modelCatalogId"));
            item.put("modelCode", row.get("modelCode"));
            item.put("calls", longOf(row, "calls"));
            item.put("totalTokens", longOf(row, "totalTokens"));
            item.put("userAmount", longOf(row, "userAmount"));
            byModel.add(item);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDate.toString());
        out.put("to", toDate.toString());
        out.put("summary", summary);
        out.put("daily", daily);
        out.put("byModel", byModel);
        return out;
    }

    // ==================== ledger ====================

    public Map<String, Object> adminLedgerQuery(Long userId, String q, String bizType, String direction,
                                                String from, String to, Long minAmount, Long maxAmount,
                                                Integer page, Integer pageSize) {
        BillFilters.Ledger f = buildLedgerFilter(userId, q, bizType, direction, from, to, minAmount, maxAmount);
        return ledgerPage(f, normalizePage(page), normalizePageSize(pageSize));
    }

    public Map<String, Object> mineLedgerQuery(long userId, String from, String to, String bizType, String direction,
                                               Integer page, Integer pageSize) {
        BillFilters.Ledger f = buildLedgerFilter(userId, null, bizType, direction, from, to, null, null);
        return ledgerPage(f, normalizePage(page), normalizePageSize(pageSize));
    }

    private BillFilters.Ledger buildLedgerFilter(Long userId, String q, String bizType, String direction,
                                                 String from, String to, Long minAmount, Long maxAmount) {
        if (minAmount != null && minAmount < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "minAmount 不能为负");
        }
        if (maxAmount != null && maxAmount < 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "maxAmount 不能为负");
        }
        BillFilters.Ledger f = new BillFilters.Ledger();
        f.userId = userId;
        f.qUserIds = resolveQUserIds(q);
        f.bizType = normalizeBizType(bizType);
        f.direction = normalizeDirection(direction);
        LocalDate[] range = parseOptionalRange(from, to);
        f.fromTime = range[0] == null ? null : range[0].atStartOfDay();
        f.toTime = range[1] == null ? null : range[1].plusDays(1).atStartOfDay();
        f.minAmount = minAmount;
        f.maxAmount = maxAmount;
        return f;
    }

    private Map<String, Object> ledgerPage(BillFilters.Ledger f, int page, int pageSize) {
        Map<String, Object> raw = queryRepository.summarizeLedger(f);
        long count = longOf(raw, "cnt");
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("inCents", longOf(raw, "inCents"));
        summary.put("outCents", longOf(raw, "outCents"));
        summary.put("netCents", longOf(raw, "netCents"));
        summary.put("count", count);

        List<Map<String, Object>> items = enrichNicknames(
                queryRepository.queryLedger(f, offset(page, pageSize), pageSize));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", count);
        out.put("page", page);
        out.put("pageSize", pageSize);
        out.put("summary", summary);
        out.put("bizTypes", queryRepository.ledgerBizTypes());
        return out;
    }

    // ==================== alerts ====================

    public Map<String, Object> adminAlertsQuery(Long userId, String q, Integer status, Integer notifyStatus,
                                                String from, String to, Integer page, Integer pageSize) {
        BillFilters.Alert f = buildAlertFilter(userId, q, status, notifyStatus, from, to);
        return alertsPage(f, normalizePage(page), normalizePageSize(pageSize), true);
    }

    public Map<String, Object> mineAlertsQuery(long userId, Integer status, String from, String to,
                                               Integer page, Integer pageSize) {
        BillFilters.Alert f = buildAlertFilter(userId, null, status, null, from, to);
        return alertsPage(f, normalizePage(page), normalizePageSize(pageSize), false);
    }

    private BillFilters.Alert buildAlertFilter(Long userId, String q, Integer status, Integer notifyStatus,
                                               String from, String to) {
        if (status != null && status != 0 && status != 1) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "status 仅支持 0 / 1");
        }
        if (notifyStatus != null && (notifyStatus < 0 || notifyStatus > 2)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "notifyStatus 仅支持 0 / 1 / 2");
        }
        BillFilters.Alert f = new BillFilters.Alert();
        f.userId = userId;
        f.qUserIds = resolveQUserIds(q);
        f.status = status;
        f.notifyStatus = notifyStatus;
        LocalDate[] range = parseOptionalRange(from, to);
        f.fromTime = range[0] == null ? null : range[0].atStartOfDay();
        f.toTime = range[1] == null ? null : range[1].plusDays(1).atStartOfDay();
        return f;
    }

    private Map<String, Object> alertsPage(BillFilters.Alert f, int page, int pageSize, boolean admin) {
        Map<String, Object> countsRaw = queryRepository.countAlerts(f);
        long all = longOf(countsRaw, "allCount");
        long open = longOf(countsRaw, "openCount");
        long acked = longOf(countsRaw, "ackedCount");
        long total;
        if (f.status == null) {
            total = all;
        } else if (f.status == 0) {
            total = open;
        } else {
            total = acked;
        }

        List<Map<String, Object>> rows = queryRepository.queryAlerts(f, offset(page, pageSize), pageSize);
        Map<Long, String> names = userAuthRepository.mapDisplayNames(userIdsOf(rows));
        Map<Long, Long> availableByUser = admin
                ? queryRepository.availableByUsers(userIdsOf(rows))
                : Collections.emptyMap();
        Map<Long, Long> thresholdByUser = new HashMap<>();

        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>(row);
            long uid = ((Number) row.get("userId")).longValue();
            String name = names.get(uid);
            item.put("nickname", StringUtils.hasText(name) ? name : ("用户" + uid));
            if (admin) {
                item.put("currentAvailableCents", availableByUser.getOrDefault(uid, 0L));
                Long threshold = thresholdByUser.get(uid);
                if (threshold == null) {
                    threshold = alertService.resolveThresholdCents(uid);
                    thresholdByUser.put(uid, threshold);
                }
                item.put("currentThresholdCents", threshold);
            }
            long available = ((Number) row.get("availableCents")).longValue();
            long threshold = ((Number) row.get("thresholdCents")).longValue();
            item.put("shortfallCents", threshold - available);
            items.add(item);
        }

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("all", all);
        counts.put("open", open);
        counts.put("acked", acked);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("total", total);
        out.put("page", page);
        out.put("pageSize", pageSize);
        out.put("counts", counts);
        return out;
    }

    // ==================== finance ====================

    public Map<String, Object> adminFinanceOverview(String from, String to, String source) {
        String src = normalizeSource(source);
        LocalDate[] range = resolveOverviewRange(from, to);
        LocalDate fromDate = range[0];
        LocalDate toDate = range[1];
        long days = ChronoUnit.DAYS.between(fromDate, toDate) + 1;
        LocalDate previousTo = fromDate.minusDays(1);
        LocalDate previousFrom = previousTo.minusDays(days - 1);

        LocalDateTime fromTime = fromDate.atStartOfDay();
        LocalDateTime toTime = toDate.plusDays(1).atStartOfDay();
        LocalDateTime prevFromTime = previousFrom.atStartOfDay();
        LocalDateTime prevToTime = previousTo.plusDays(1).atStartOfDay();

        Map<String, Object> cur = queryRepository.financeAggregate(fromTime, toTime, src);
        Map<String, Object> prev = queryRepository.financeAggregate(prevFromTime, prevToTime, src);

        long revenue = longOf(cur, "revenueCents");
        long cost = longOf(cur, "costCents");
        long profit = longOf(cur, "profitCents");
        long calls = longOf(cur, "calls");
        Double margin = marginRate(revenue, profit);
        long prevRevenue = longOf(prev, "revenueCents");
        long prevCost = longOf(prev, "costCents");
        long prevProfit = longOf(prev, "profitCents");
        long prevCalls = longOf(prev, "calls");
        Double prevMargin = marginRate(prevRevenue, prevProfit);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("revenueCents", revenue);
        summary.put("costCents", cost);
        summary.put("profitCents", profit);
        summary.put("marginRate", margin);
        summary.put("calls", calls);
        summary.put("promptTokens", longOf(cur, "promptTokens"));
        summary.put("completionTokens", longOf(cur, "completionTokens"));
        summary.put("totalTokens", longOf(cur, "totalTokens"));

        Map<String, Object> previous = new LinkedHashMap<>();
        previous.put("revenueCents", prevRevenue);
        previous.put("costCents", prevCost);
        previous.put("profitCents", prevProfit);
        previous.put("marginRate", prevMargin);
        previous.put("calls", prevCalls);

        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("revenuePct", changePct(revenue, prevRevenue));
        changes.put("costPct", changePct(cost, prevCost));
        changes.put("profitPct", changePct(profit, prevProfit));
        changes.put("marginPts", marginPts(margin, prevMargin));

        Map<String, Map<String, Object>> dailyByDate = new HashMap<>();
        for (Map<String, Object> row : queryRepository.financeDaily(fromTime, toTime, src)) {
            dailyByDate.put(String.valueOf(row.get("date")), row);
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        for (LocalDate d = fromDate; !d.isAfter(toDate); d = d.plusDays(1)) {
            String key = d.toString();
            Map<String, Object> row = dailyByDate.get(key);
            long r = row == null ? 0L : longOf(row, "revenueCents");
            long c = row == null ? 0L : longOf(row, "costCents");
            long p = row == null ? 0L : longOf(row, "profitCents");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", key);
            item.put("revenueCents", r);
            item.put("costCents", c);
            item.put("profitCents", p);
            item.put("marginRate", marginRate(r, p));
            item.put("calls", row == null ? 0L : longOf(row, "calls"));
            daily.add(item);
        }

        Map<String, Map<String, Object>> sourceRows = new HashMap<>();
        for (Map<String, Object> row : queryRepository.financeBySource(fromTime, toTime, src)) {
            sourceRows.put(String.valueOf(row.get("source")), row);
        }
        List<Map<String, Object>> bySource = new ArrayList<>();
        for (String s : SOURCES) {
            Map<String, Object> row = sourceRows.get(s);
            long r = row == null ? 0L : longOf(row, "revenueCents");
            long c = row == null ? 0L : longOf(row, "costCents");
            long p = row == null ? 0L : longOf(row, "profitCents");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("source", s);
            item.put("revenueCents", r);
            item.put("costCents", c);
            item.put("profitCents", p);
            item.put("marginRate", marginRate(r, p));
            item.put("calls", row == null ? 0L : longOf(row, "calls"));
            item.put("revenueShare", revenue <= 0 ? 0.0 : sharePct(r, revenue));
            bySource.add(item);
        }

        List<Map<String, Object>> topModels = new ArrayList<>();
        for (Map<String, Object> row : queryRepository.financeTopModels(fromTime, toTime, src)) {
            long r = longOf(row, "revenueCents");
            long c = longOf(row, "costCents");
            long p = longOf(row, "profitCents");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("modelCatalogId", row.get("modelCatalogId"));
            item.put("modelCode", row.get("modelCode"));
            item.put("calls", longOf(row, "calls"));
            item.put("revenueCents", r);
            item.put("costCents", c);
            item.put("profitCents", p);
            item.put("marginRate", marginRate(r, p));
            topModels.add(item);
        }

        Map<String, Object> auxiliary = new LinkedHashMap<>();
        auxiliary.put("pendingAlerts", queryRepository.countPendingAlerts());
        auxiliary.put("negativeProfitCalls", longOf(cur, "negativeProfitCalls"));
        auxiliary.put("abnormalCalls", longOf(cur, "abnormalCalls"));
        auxiliary.put("userBalanceCents", queryRepository.sumAllAvailableCents());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", fromDate.toString());
        out.put("to", toDate.toString());
        out.put("previousFrom", previousFrom.toString());
        out.put("previousTo", previousTo.toString());
        out.put("summary", summary);
        out.put("previous", previous);
        out.put("changes", changes);
        out.put("daily", daily);
        out.put("bySource", bySource);
        out.put("topModels", topModels);
        out.put("auxiliary", auxiliary);
        return out;
    }

    // ==================== internal key summary ====================

    public Map<String, Object> internalKeySummary(List<Long> apiKeyIds) {
        Set<Long> distinct = new LinkedHashSet<>();
        if (apiKeyIds != null) {
            for (Long id : apiKeyIds) {
                if (id != null) {
                    distinct.add(id);
                }
            }
        }
        if (distinct.size() > 1000) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "apiKeyIds 最多 1000 个");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summaries", queryRepository.summarizeUsageByKeyIds(new ArrayList<>(distinct)));
        return out;
    }

    // ==================== helpers ====================

    private List<Long> resolveQUserIds(String q) {
        if (!StringUtils.hasText(q)) {
            return null;
        }
        return userAuthRepository.searchUserIds(q.trim());
    }

    private static String normalizeSource(String source) {
        if (!StringUtils.hasText(source)) {
            return null;
        }
        String s = source.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(s)) {
            return null;
        }
        if ("API".equals(s) || "CHAT".equals(s)) {
            return s;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "source 仅支持 API / CHAT / ALL");
    }

    private static String normalizeBizType(String bizType) {
        if (!StringUtils.hasText(bizType)) {
            return null;
        }
        String s = bizType.trim();
        return "ALL".equalsIgnoreCase(s) ? null : s;
    }

    private static String normalizeDirection(String direction) {
        if (!StringUtils.hasText(direction)) {
            return null;
        }
        String s = direction.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(s)) {
            return null;
        }
        if ("IN".equals(s) || "OUT".equals(s)) {
            return s;
        }
        throw new BusinessException(ResultCode.PARAM_ERROR, "direction 仅支持 IN / OUT / ALL");
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static LocalDate parseDate(String raw, String field) {
        try {
            return LocalDate.parse(raw.trim(), java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException ex) {
            throw new BusinessException(ResultCode.PARAM_ERROR, field + " 日期格式应为 yyyy-MM-dd");
        }
    }

    /** 可选时间范围，包含首尾两天；非法或 from>to 报 PARAM_ERROR。 */
    private static LocalDate[] parseOptionalRange(String from, String to) {
        LocalDate fromDate = StringUtils.hasText(from) ? parseDate(from, "from") : null;
        LocalDate toDate = StringUtils.hasText(to) ? parseDate(to, "to") : null;
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "from 不能晚于 to");
        }
        return new LocalDate[]{fromDate, toDate};
    }

    /** 缺省 to=今天、from=to-6 天；非法或 from>to 报 PARAM_ERROR，范围最多 366 天。 */
    private static LocalDate[] resolveOverviewRange(String from, String to) {
        LocalDate today = LocalDate.now();
        LocalDate fromDate = StringUtils.hasText(from) ? parseDate(from, "from") : null;
        LocalDate toDate = StringUtils.hasText(to) ? parseDate(to, "to") : null;
        if (toDate == null) {
            toDate = today;
        }
        if (fromDate == null) {
            fromDate = toDate.minusDays(6);
        }
        if (fromDate.isAfter(toDate)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "from 不能晚于 to");
        }
        long days = ChronoUnit.DAYS.between(fromDate, toDate) + 1;
        if (days > 366) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "时间范围不能超过 366 天");
        }
        return new LocalDate[]{fromDate, toDate};
    }

    private static int normalizePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private static int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return 20;
        }
        return Math.min(pageSize, 100);
    }

    private static long offset(int page, int pageSize) {
        return (long) (page - 1) * pageSize;
    }

    private static long longOf(Map<String, Object> row, String key) {
        Object v = row == null ? null : row.get(key);
        if (v instanceof Number) {
            return ((Number) v).longValue();
        }
        if (v == null) {
            return 0L;
        }
        try {
            return new BigDecimal(String.valueOf(v)).longValue();
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    /** 毛利/收入为百分数（0--100，保留 2 位）；revenue<=0 时 null。 */
    private static Double marginRate(long revenue, long profit) {
        if (revenue <= 0) {
            return null;
        }
        return BigDecimal.valueOf(profit)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(revenue), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /** 环比：(current-prev)/prev*100，保留 2 位；prev 为 0 或 null 时为 null。 */
    private static Double changePct(Long current, Long previous) {
        if (current == null || previous == null || previous == 0L) {
            return null;
        }
        return BigDecimal.valueOf(current).subtract(BigDecimal.valueOf(previous))
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previous), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static Double marginPts(Double current, Double previous) {
        if (current == null || previous == null) {
            return null;
        }
        return BigDecimal.valueOf(current).subtract(BigDecimal.valueOf(previous))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /** 收入占比百分数，保留 2 位；总营收<=0 时 0.0。 */
    private static double sharePct(long part, long total) {
        if (total <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(part)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private Set<Long> userIdsOf(List<Map<String, Object>> rows) {
        Set<Long> ids = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Object raw = row.get("userId");
            if (raw instanceof Number) {
                ids.add(((Number) raw).longValue());
            }
        }
        return ids;
    }

    /** 给管理端行补 nickname（优先 nickname/手机号，取不到则「用户+id」）。 */
    private List<Map<String, Object>> enrichNicknames(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) {
            return rows == null ? new ArrayList<>() : rows;
        }
        Map<Long, String> names = userAuthRepository.mapDisplayNames(userIdsOf(rows));
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> copy = new LinkedHashMap<>(row);
            Object raw = row.get("userId");
            if (raw instanceof Number) {
                long uid = ((Number) raw).longValue();
                String name = names.get(uid);
                copy.put("nickname", StringUtils.hasText(name) ? name : ("用户" + uid));
            }
            out.add(copy);
        }
        return out;
    }
}
