package com.zhishuan.bill.service;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.AlipayConfig;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.domain.AlipayTradePrecreateModel;
import com.alipay.api.domain.AlipayTradeQueryModel;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradePrecreateRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradePrecreateResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.zhishuan.bill.config.AlipayProperties;
import com.zhishuan.bill.repo.PayOrderRepository;
import com.zhishuan.common.exception.BusinessException;
import com.zhishuan.common.result.ResultCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AlipayPayService {

    private static final Logger log = LoggerFactory.getLogger(AlipayPayService.class);
    private static final String CHANNEL = "ALIPAY";

    private final AlipayProperties alipayProperties;
    private final PayOrderRepository payOrderRepository;
    private final PaySettlementService paySettlementService;

    public AlipayPayService(AlipayProperties alipayProperties,
                            PayOrderRepository payOrderRepository,
                            PaySettlementService paySettlementService) {
        this.alipayProperties = alipayProperties;
        this.payOrderRepository = payOrderRepository;
        this.paySettlementService = paySettlementService;
    }

    public Map<String, Object> precreate(long userId, long amountCents) {
        if (amountCents <= 0) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "充值金额须为正数");
        }
        if (amountCents > 1_000_000_00L) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "单笔充值过大");
        }
        requireConfigured();

        String outTradeNo = "ZS" + System.currentTimeMillis()
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        long orderId = payOrderRepository.insert(userId, amountCents, CHANNEL, outTradeNo);

        String yuan = centsToYuan(amountCents);
        try {
            AlipayClient client = buildClient();
            AlipayTradePrecreateRequest request = new AlipayTradePrecreateRequest();
            AlipayTradePrecreateModel model = new AlipayTradePrecreateModel();
            model.setOutTradeNo(outTradeNo);
            model.setTotalAmount(yuan);
            model.setSubject("织算余额充值");
            model.setProductCode("FACE_TO_FACE_PAYMENT");
            request.setBizModel(model);
            request.setNotifyUrl(alipayProperties.getNotifyUrl());
            if (StringUtils.hasText(alipayProperties.getAuthToken())) {
                request.putOtherTextParam("app_auth_token", alipayProperties.getAuthToken().trim());
            }

            AlipayTradePrecreateResponse response = client.execute(request);
            if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getQrCode())) {
                String sub = response == null ? "无响应" : response.getSubMsg();
                if (!StringUtils.hasText(sub) && response != null) {
                    sub = response.getMsg();
                }
                log.warn("支付宝 precreate 失败 outTradeNo={} msg={}", outTradeNo, sub);
                throw new BusinessException(ResultCode.BUSINESS_ERROR,
                        "支付宝下单失败：" + (sub == null ? "未知" : sub));
            }

            Map<String, Object> out = new HashMap<>();
            out.put("orderId", orderId);
            out.put("outTradeNo", outTradeNo);
            out.put("amountCents", amountCents);
            out.put("amountYuan", yuan);
            out.put("qrCode", response.getQrCode());
            out.put("status", PayOrderRepository.STATUS_PENDING);
            out.put("channel", CHANNEL);
            return out;
        } catch (BusinessException ex) {
            throw ex;
        } catch (AlipayApiException ex) {
            log.error("支付宝 precreate 异常 outTradeNo={}", outTradeNo, ex);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付宝不可用");
        }
    }

    public Map<String, Object> orderStatus(long userId, String outTradeNo) {
        Map<String, Object> order = requireOwnOrder(userId, outTradeNo);
        if (((Number) order.get("status")).intValue() == PayOrderRepository.STATUS_PAID) {
            return toView(order);
        }
        trySyncFromAlipay(order);
        return toView(payOrderRepository.findByOutTradeNo(outTradeNo.trim()));
    }

    /** 异步通知：验签通过且交易成功则入账；返回支付宝要求的 success/failure。 */
    public String handleNotify(Map<String, String> params) {
        try {
            requireConfigured();
            boolean ok = AlipaySignature.rsaCheckV1(
                    params,
                    alipayProperties.getAlipayPublicKey().trim(),
                    "UTF-8",
                    "RSA2"
            );
            if (!ok) {
                log.warn("支付宝回调验签失败");
                return "failure";
            }
            String tradeStatus = params.get("trade_status");
            if (!"TRADE_SUCCESS".equals(tradeStatus) && !"TRADE_FINISHED".equals(tradeStatus)) {
                return "success";
            }
            paySettlementService.creditIfPending(
                    params.get("out_trade_no"),
                    params.get("total_amount"),
                    params.get("trade_no")
            );
            return "success";
        } catch (Exception ex) {
            log.error("支付宝回调处理失败", ex);
            return "failure";
        }
    }

    public Map<String, Object> localSimulatePaid(long userId, String outTradeNo) {
        if (!alipayProperties.isAllowLocalSimulate()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "未开启本地模拟支付");
        }
        Map<String, Object> order = requireOwnOrder(userId, outTradeNo);
        if (((Number) order.get("status")).intValue() == PayOrderRepository.STATUS_PAID) {
            return toView(order);
        }
        long amountCents = ((Number) order.get("amount")).longValue();
        paySettlementService.creditIfPending(outTradeNo.trim(), centsToYuan(amountCents), "LOCAL_SIMULATE");
        return toView(payOrderRepository.findByOutTradeNo(outTradeNo.trim()));
    }

    private void trySyncFromAlipay(Map<String, Object> order) {
        String outTradeNo = (String) order.get("outTradeNo");
        try {
            AlipayClient client = buildClient();
            AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
            AlipayTradeQueryModel model = new AlipayTradeQueryModel();
            model.setOutTradeNo(outTradeNo);
            request.setBizModel(model);
            if (StringUtils.hasText(alipayProperties.getAuthToken())) {
                request.putOtherTextParam("app_auth_token", alipayProperties.getAuthToken().trim());
            }
            AlipayTradeQueryResponse response = client.execute(request);
            if (response == null || !response.isSuccess()) {
                return;
            }
            String st = response.getTradeStatus();
            if (!"TRADE_SUCCESS".equals(st) && !"TRADE_FINISHED".equals(st)) {
                return;
            }
            paySettlementService.creditIfPending(outTradeNo, response.getTotalAmount(), response.getTradeNo());
        } catch (Exception ex) {
            log.debug("查单同步跳过 outTradeNo={} reason={}", outTradeNo, ex.getMessage());
        }
    }

    private Map<String, Object> requireOwnOrder(long userId, String outTradeNo) {
        if (!StringUtils.hasText(outTradeNo)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "outTradeNo 不能为空");
        }
        Map<String, Object> order = payOrderRepository.findByOutTradeNo(outTradeNo.trim());
        if (order == null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "支付单不存在");
        }
        if (((Number) order.get("userId")).longValue() != userId) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }
        return order;
    }

    private Map<String, Object> toView(Map<String, Object> order) {
        Map<String, Object> m = new HashMap<>();
        m.put("orderId", order.get("id"));
        m.put("outTradeNo", order.get("outTradeNo"));
        m.put("amountCents", order.get("amount"));
        m.put("amountYuan", centsToYuan(((Number) order.get("amount")).longValue()));
        m.put("channel", order.get("channel"));
        m.put("status", order.get("status"));
        m.put("paidBatchId", order.get("paidBatchId"));
        m.put("createdAt", order.get("createdAt"));
        return m;
    }

    private void requireConfigured() {
        if (!alipayProperties.isConfigured()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付宝未配置");
        }
    }

    private AlipayClient buildClient() throws AlipayApiException {
        AlipayConfig config = new AlipayConfig();
        config.setServerUrl(alipayProperties.getServerUrl());
        config.setAppId(alipayProperties.getAppId().trim());
        config.setPrivateKey(alipayProperties.getPrivateKey().trim());
        config.setFormat("json");
        config.setAlipayPublicKey(alipayProperties.getAlipayPublicKey().trim());
        config.setCharset("UTF-8");
        config.setSignType("RSA2");
        config.setConnectTimeout(15000);
        config.setReadTimeout(60000);
        return new DefaultAlipayClient(config);
    }

    static String centsToYuan(long cents) {
        return BigDecimal.valueOf(cents).movePointLeft(2).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }
}
