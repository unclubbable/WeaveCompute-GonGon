package com.zhishuan.bill.web;

import com.zhishuan.common.security.UserPrincipal;
import com.zhishuan.bill.service.AlipayPayService;
import com.zhishuan.bill.web.dto.AlipayLocalSimulateRequest;
import com.zhishuan.bill.web.dto.AlipayPrecreateRequest;
import com.zhishuan.common.result.Result;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/bill/pay")
public class AlipayPayController {

    private final AlipayPayService alipayPayService;

    public AlipayPayController(AlipayPayService alipayPayService) {
        this.alipayPayService = alipayPayService;
    }

    /** 本页扫码：返回 qrCode，前端生成二维码。 */
    @PostMapping("/alipay/precreate")
    public Result<Map<String, Object>> precreate(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                 @Validated @RequestBody AlipayPrecreateRequest req) {
        return Result.ok(alipayPayService.precreate(principal.getUserId(), req.getAmountCents()));
    }

    /** 查询支付单；若支付宝已付但回调未到，会尝试查单入账。 */
    @GetMapping("/orders/{outTradeNo}")
    public Result<Map<String, Object>> orderStatus(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                   @PathVariable String outTradeNo) {
        return Result.ok(alipayPayService.orderStatus(principal.getUserId(), outTradeNo));
    }

    /**
     * 支付宝异步通知（无 JWT）。须返回纯文本 success。
     */
    @PostMapping(value = "/alipay/notify", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public String notify(@RequestParam Map<String, String> params) {
        return alipayPayService.handleNotify(params);
    }

    /**
     * 本地联调：无公网回调时模拟支付成功（需 zhishuan.alipay.allow-local-simulate=true）。
     */
    @PostMapping("/alipay/local-simulate")
    public Result<Map<String, Object>> localSimulate(@RequestAttribute(UserPrincipal.REQUEST_ATTR) UserPrincipal principal,
                                                     @Validated @RequestBody AlipayLocalSimulateRequest req) {
        return Result.ok(alipayPayService.localSimulatePaid(principal.getUserId(), req.getOutTradeNo()));
    }
}
