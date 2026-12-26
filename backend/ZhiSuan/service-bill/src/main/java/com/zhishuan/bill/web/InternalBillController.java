package com.zhishuan.bill.web;

import com.zhishuan.bill.service.BillingService;
import com.zhishuan.bill.service.BillQueryService;
import com.zhishuan.bill.service.UserDataCleanupService;
import com.zhishuan.bill.web.dto.AdjustRequest;
import com.zhishuan.bill.web.dto.ChargeUsageRequest;
import com.zhishuan.bill.web.dto.KeySummaryRequest;
import com.zhishuan.bill.web.dto.RegisterGiftRequest;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/bill/internal")
public class InternalBillController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FMT_T = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final BillingService billingService;
    private final BillQueryService billQueryService;
    private final UserDataCleanupService userDataCleanupService;

    public InternalBillController(BillingService billingService, BillQueryService billQueryService,
                                  UserDataCleanupService userDataCleanupService) {
        this.billingService = billingService;
        this.billQueryService = billQueryService;
        this.userDataCleanupService = userDataCleanupService;
    }

    /** service-user 删除用户时调用：清理账单库该用户的全部数据。 */
    @DeleteMapping("/users/{userId}/data")
    public Result<Map<String, Object>> deleteUserData(@PathVariable long userId) {
        return Result.ok(userDataCleanupService.deleteAll(userId));
    }

    @PostMapping("/register-gift")
    public Result<Map<String, Object>> registerGift(@Validated @RequestBody RegisterGiftRequest req) {
        return Result.ok(billingService.registerGift(req.getUserId()));
    }

    @PostMapping("/adjust")
    public Result<Map<String, Object>> adjust(@Validated @RequestBody AdjustRequest req) {
        boolean permanent = Boolean.TRUE.equals(req.getPermanent());
        LocalDateTime expireAt = null;
        if (req.getAmountCents() > 0 && !permanent) {
            expireAt = parseExpire(req.getExpireAt());
        }
        return Result.ok(billingService.adjust(
                req.getUserId(), req.getAmountCents(), permanent, expireAt, req.getRemark()
        ));
    }

    @GetMapping("/wallet/{userId}/available")
    public Result<Map<String, Object>> available(@PathVariable long userId) {
        Map<String, Object> m = new HashMap<>();
        m.put("userId", userId);
        m.put("availableCents", billingService.available(userId));
        return Result.ok(m);
    }

    @PostMapping("/usage/charge")
    public Result<Map<String, Object>> charge(@Validated @RequestBody ChargeUsageRequest req) {
        return Result.ok(billingService.chargeUsage(
                req.getUserId(), req.getApiKeyId(), req.getModelCatalogId(), req.getModelCode(),
                req.getChannelId(), req.getContractId(),
                req.getPromptTokens(), req.getCompletionTokens(),
                req.getPriceIn(), req.getPriceOut(), req.getCostIn(), req.getCostOut(),
                req.getSource(), req.getRequestId()
        ));
    }

    /** service-model 用：按 apiKeyIds 取用量汇总（只含调用方可见的用量字段，不含成本/费用）。 */
    @PostMapping("/usage/key-summary")
    public Result<Map<String, Object>> keySummary(@RequestBody(required = false) KeySummaryRequest req) {
        return Result.ok(billQueryService.internalKeySummary(req == null ? null : req.getApiKeyIds()));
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
