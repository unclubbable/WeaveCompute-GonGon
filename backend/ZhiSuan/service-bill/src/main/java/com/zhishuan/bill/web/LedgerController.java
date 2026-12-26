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
@RequestMapping("/api/bill/ledger")
public class LedgerController {

    private final BillingService billingService;
    private final BillQueryService billQueryService;

    public LedgerController(BillingService billingService, BillQueryService billQueryService) {
        this.billingService = billingService;
        this.billQueryService = billQueryService;
    }

    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) Integer limit) {
        return Result.ok(billingService.ledgerMine(principal.getUserId(), limit));
    }

    /** 我的账本流水查询（固定当前用户）。 */
    @GetMapping("/mine/query")
    public Result<Map<String, Object>> mineQuery(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) String from,
                                                 @RequestParam(required = false) String to,
                                                 @RequestParam(required = false) String bizType,
                                                 @RequestParam(required = false) String direction,
                                                 @RequestParam(required = false) Integer page,
                                                 @RequestParam(required = false) Integer pageSize) {
        return Result.ok(billQueryService.mineLedgerQuery(
                principal.getUserId(), from, to, bizType, direction, page, pageSize
        ));
    }
}
