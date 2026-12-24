package com.zhishuan.bill.web;

import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.bill.service.BillingService;
import com.zhishuan.bill.web.dto.RechargeMockRequest;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.Result;
import com.zhishuan.common.result.ResultCode;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bill/wallet")
public class WalletController {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FMT_T = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final BillingService billingService;

    public WalletController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/mine")
    public Result<Map<String, Object>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal) {
        return Result.ok(billingService.walletMine(principal.getUserId()));
    }

    @GetMapping("/batches")
    public Result<List<Map<String, Object>>> batches(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal) {
        return Result.ok(billingService.batchesMine(principal.getUserId()));
    }

    @PostMapping("/recharge-mock")
    public Result<Map<String, Object>> rechargeMock(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                    @Validated @RequestBody RechargeMockRequest req) {
        boolean permanent = !Boolean.FALSE.equals(req.getPermanent()) && !StringUtils.hasText(req.getExpireAt());
        LocalDateTime expireAt = null;
        if (!permanent) {
            expireAt = parseExpire(req.getExpireAt());
            permanent = false;
        }
        if (Boolean.TRUE.equals(req.getPermanent())) {
            permanent = true;
            expireAt = null;
        }
        return Result.ok(billingService.rechargeMock(principal.getUserId(), req.getAmountCents(), permanent, expireAt));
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
