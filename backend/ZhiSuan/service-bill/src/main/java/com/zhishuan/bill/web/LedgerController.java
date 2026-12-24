package com.zhishuan.bill.web;

import com.zhishuan.common.security.UserPrincipal;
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

    public LedgerController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/mine")
    public Result<List<Map<String, Object>>> mine(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @RequestParam(required = false) Integer limit) {
        return Result.ok(billingService.ledgerMine(principal.getUserId(), limit));
    }
}
