package com.zhishuan.bill.web;

import com.zhishuan.bill.service.AlertService;
import com.zhishuan.bill.service.BillQueryService;
import com.zhishuan.bill.service.BillingService;
import com.zhishuan.bill.web.dto.AdjustRequest;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bill/admin")
public class AdminBillController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FMT_T = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final BillingService billingService;
    private final AlertService alertService;
    private final BillQueryService billQueryService;

    public AdminBillController(BillingService billingService, AlertService alertService,
                               BillQueryService billQueryService) {
        this.billingService = billingService;
        this.alertService = alertService;
        this.billQueryService = billQueryService;
    }

    @PostMapping("/grant")
    public Result<Map<String, Object>> grant(@Validated @RequestBody AdjustRequest req) {
        boolean permanent = Boolean.TRUE.equals(req.getPermanent());
        LocalDateTime expireAt = null;
        if (!permanent) {
            expireAt = parseExpire(req.getExpireAt());
        }
        return Result.ok(billingService.adjust(
                req.getUserId(), req.getAmountCents(), permanent, expireAt, req.getRemark()
        ));
    }

    @GetMapping("/ledger")
    public Result<List<Map<String, Object>>> ledger(@RequestParam(required = false) Long userId,
                                                    @RequestParam(required = false) Integer limit) {
        return Result.ok(billingService.ledgerAdmin(userId, limit));
    }

    @GetMapping("/usage")
    public Result<List<Map<String, Object>>> usage(@RequestParam(required = false) Long userId,
                                                   @RequestParam(required = false) Integer limit) {
        return Result.ok(billingService.usageAdmin(userId, limit));
    }

    @GetMapping("/alerts")
    public Result<List<Map<String, Object>>> alerts(@RequestParam(required = false) Long userId,
                                                    @RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) Integer limit) {
        return Result.ok(alertService.listAdmin(userId, status, limit));
    }

    /** 管理端调用流水查询：服务端筛选/分页/全量统计。 */
    @GetMapping("/usage/query")
    public Result<Map<String, Object>> usageQuery(@RequestParam(required = false) Long userId,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(required = false) Long apiKeyId,
                                                  @RequestParam(required = false) String source,
                                                  @RequestParam(required = false) Long modelCatalogId,
                                                  @RequestParam(required = false) String modelCode,
                                                  @RequestParam(required = false) Long usageId,
                                                  @RequestParam(required = false) String from,
                                                  @RequestParam(required = false) String to,
                                                  @RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer pageSize) {
        return Result.ok(billQueryService.adminUsageQuery(
                userId, q, apiKeyId, source, modelCatalogId, modelCode, usageId, from, to, page, pageSize
        ));
    }

    /** 管理端账本流水查询：服务端筛选/分页/全量统计 + 全局 bizTypes。 */
    @GetMapping("/ledger/query")
    public Result<Map<String, Object>> ledgerQuery(@RequestParam(required = false) Long userId,
                                                   @RequestParam(required = false) String q,
                                                   @RequestParam(required = false) String bizType,
                                                   @RequestParam(required = false) String direction,
                                                   @RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to,
                                                   @RequestParam(required = false) Long minAmount,
                                                   @RequestParam(required = false) Long maxAmount,
                                                   @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer pageSize) {
        return Result.ok(billQueryService.adminLedgerQuery(
                userId, q, bizType, direction, from, to, minAmount, maxAmount, page, pageSize
        ));
    }

    /** 管理端余额预警查询：服务端筛选/分页/计数 + 当前余额与生效阈值。 */
    @GetMapping("/alerts/query")
    public Result<Map<String, Object>> alertsQuery(@RequestParam(required = false) Long userId,
                                                   @RequestParam(required = false) String q,
                                                   @RequestParam(required = false) Integer status,
                                                   @RequestParam(required = false) Integer notifyStatus,
                                                   @RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to,
                                                   @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer pageSize) {
        return Result.ok(billQueryService.adminAlertsQuery(
                userId, q, status, notifyStatus, from, to, page, pageSize
        ));
    }

    /** 管理端财务分析概览（新）：日趋势/source/topModels/环比/辅助指标。 */
    @GetMapping("/finance/overview")
    public Result<Map<String, Object>> financeOverview(@RequestParam(required = false) String from,
                                                       @RequestParam(required = false) String to,
                                                       @RequestParam(required = false) String source) {
        return Result.ok(billQueryService.adminFinanceOverview(from, to, source));
    }

    @PutMapping("/alerts/{id}/ack")
    public Result<Map<String, Object>> ackAlert(@PathVariable long id) {
        return Result.ok(alertService.ack(id));
    }

    private static LocalDateTime parseExpire(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "非永久须指定过期时间");
        }
        try {
            return LocalDateTime.parse(raw.trim(), FMT);
        } catch (DateTimeParseException ignore) {
            try {
                return LocalDateTime.parse(raw.trim(), FMT_T);
            } catch (DateTimeParseException ex) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "过期时间格式错误");
            }
        }
    }
}
