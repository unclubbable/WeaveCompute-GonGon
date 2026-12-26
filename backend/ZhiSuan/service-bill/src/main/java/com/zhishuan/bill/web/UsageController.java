package com.zhishuan.bill.web;

import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.bill.service.BillQueryService;
import com.zhishuan.bill.service.BillingService;
import com.zhishuan.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bill/usage")
public class UsageController {

    private final BillingService billingService;
    private final BillQueryService billQueryService;

    public UsageController(BillingService billingService, BillQueryService billQueryService) {
        this.billingService = billingService;
        this.billQueryService = billQueryService;
    }

    /** 旧接口：保留数组，但去除上游成本/费用/渠道/合同等敏感字段。 */
    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) Integer limit) {
        return Result.ok(billingService.usageMine(principal.getUserId(), limit));
    }

    /** 我的调用流水查询（固定当前用户，忽略外部 userId）。 */
    @GetMapping("/mine/query")
    public Result<Map<String, Object>> mineQuery(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) String from,
                                                 @RequestParam(required = false) String to,
                                                 @RequestParam(required = false) String source,
                                                 @RequestParam(required = false) Long apiKeyId,
                                                 @RequestParam(required = false) Long modelCatalogId,
                                                 @RequestParam(required = false) String modelCode,
                                                 @RequestParam(required = false) Integer page,
                                                 @RequestParam(required = false) Integer pageSize) {
        return Result.ok(billQueryService.mineUsageQuery(
                principal.getUserId(), from, to, source, apiKeyId, modelCatalogId, modelCode, page, pageSize
        ));
    }

    /** 我的调用概览：日趋势 + 按模型 Top8（仅本人，无成本字段）。 */
    @GetMapping("/mine/overview")
    public Result<Map<String, Object>> mineOverview(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                    @RequestParam(required = false) String from,
                                                    @RequestParam(required = false) String to) {
        return Result.ok(billQueryService.mineUsageOverview(principal.getUserId(), from, to));
    }
}
