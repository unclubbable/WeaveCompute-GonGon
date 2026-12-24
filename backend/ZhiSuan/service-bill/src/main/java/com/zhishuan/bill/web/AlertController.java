package com.zhishuan.bill.web;

import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.bill.service.AlertService;
import com.zhishuan.bill.web.dto.AlertThresholdRequest;
import com.zhishuan.common.result.Result;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bill/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    /** 站内：我的余额预警记录 */
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) Integer limit) {
        return Result.ok(alertService.listMine(principal.getUserId(), limit));
    }

    /** 查我的预警阈值（自设 / 平台默认 / 当前生效） */
    @GetMapping("/threshold")
    public Result<Map<String, Object>> threshold(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal) {
        return Result.ok(alertService.thresholdMine(principal.getUserId()));
    }

    /** 设置我的预警阈值（单位分，例如 500=5 元） */
    @PutMapping("/threshold")
    public Result<Map<String, Object>> setThreshold(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                  @Validated @RequestBody AlertThresholdRequest req) {
        return Result.ok(alertService.setThreshold(principal.getUserId(), req.getThresholdCents()));
    }

    /** 清除自设，恢复平台默认阈值 */
    @DeleteMapping("/threshold")
    public Result<Map<String, Object>> resetThreshold(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal) {
        return Result.ok(alertService.resetThreshold(principal.getUserId()));
    }
}
