package com.zhishuan.bill.web;

import com.zhishuan.bill.service.AlertService;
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

    public AdminBillController(BillingService billingService, AlertService alertService) {
        this.billingService = billingService;
        this.alertService = alertService;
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
