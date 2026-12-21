package com.zhishuan.bill.service;

import com.zhishuan.bill.repo.PayOrderRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 支付成功入账（独立 Bean，保证 @Transactional 生效）。
 */
@Service
public class PaySettlementService {

    private static final Logger log = LoggerFactory.getLogger(PaySettlementService.class);

    private final PayOrderRepository payOrderRepository;
    private final BillingService billingService;

    public PaySettlementService(PayOrderRepository payOrderRepository, BillingService billingService) {
        this.payOrderRepository = payOrderRepository;
        this.billingService = billingService;
    }

    @Transactional
    public void creditIfPending(String outTradeNo, String totalAmountYuan, String tradeNo) {
        if (!StringUtils.hasText(outTradeNo)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "缺少商户单号");
        }
        Map<String, Object> order = payOrderRepository.findByOutTradeNoForUpdate(outTradeNo.trim());
        if (order == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "支付单不存在");
        }
        if (((Number) order.get("status")).intValue() == PayOrderRepository.STATUS_PAID) {
            return;
        }
        if (((Number) order.get("status")).intValue() != PayOrderRepository.STATUS_PENDING) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付单状态不可入账");
        }

        long amountCents = ((Number) order.get("amount")).longValue();
        if (StringUtils.hasText(totalAmountYuan)) {
            long notified = yuanToCents(totalAmountYuan.trim());
            if (notified != amountCents) {
                log.warn("金额不一致 outTradeNo={} expect={} actual={}", outTradeNo, amountCents, notified);
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付金额不一致");
            }
        }

        long userId = ((Number) order.get("userId")).longValue();
        String remark = "支付宝充值" + (StringUtils.hasText(tradeNo) ? (" " + tradeNo.trim()) : "");
        Map<String, Object> grant = billingService.grant(userId, amountCents, true, null, remark, "RECHARGE");
        long batchId = ((Number) grant.get("batchId")).longValue();
        long orderId = ((Number) order.get("id")).longValue();
        if (!payOrderRepository.markPaid(orderId, batchId)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付单入账冲突");
        }
    }

    static long yuanToCents(String yuan) {
        return new BigDecimal(yuan).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }
}
