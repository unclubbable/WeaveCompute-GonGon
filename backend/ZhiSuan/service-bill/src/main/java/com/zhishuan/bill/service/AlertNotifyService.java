package com.zhishuan.bill.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhishuan.bill.config.AlertProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 余额预警的可选 MQ 通知。
 * <p>
 * 站内列表 / ack / 用户阈值以表 {@code zs_balance_alert} 为准，不经过本类、不依赖 MQ。
 * 仅在新建未处理预警后，若 {@code zhishuan.alert.mq-enabled=true}，向 Rabbit 发
 * {@code BALANCE_LOW}（供短信/邮件等订阅；本仓库暂无消费者，默认关闭）。
 * 发送失败只记日志并返回 false，已插入的预警行不回滚，扣费流程不受影响。
 */
@Service
public class AlertNotifyService {

    private static final Logger log = LoggerFactory.getLogger(AlertNotifyService.class);

    private final AlertProperties alertProperties;
    private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
    private final ObjectMapper objectMapper;

    public AlertNotifyService(AlertProperties alertProperties,
                              ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
                              ObjectMapper objectMapper) {
        this.alertProperties = alertProperties;
        this.rabbitTemplateProvider = rabbitTemplateProvider;
        this.objectMapper = objectMapper;
    }

    /**
     * 尝试把「余额过低」事件发到 MQ。
     *
     * @return true 已发出；false 未开 MQ / 无 RabbitTemplate / 发送失败（站内预警仍有效）
     */
    public boolean publishBalanceLow(long alertId, long userId, long availableCents, long thresholdCents) {
        if (!alertProperties.isMqEnabled()) {
            log.info("余额预警已写入库，跳过 MQ（mq-enabled=false） alertId={} userId={} available={} threshold={}",
                    alertId, userId, availableCents, thresholdCents);
            return false;
        }
        RabbitTemplate rabbit = rabbitTemplateProvider.getIfAvailable();
        if (rabbit == null) {
            log.warn("余额预警 MQ 已开但 RabbitTemplate 不可用 alertId={}", alertId);
            return false;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("type", "BALANCE_LOW");
            body.put("alertId", alertId);
            body.put("userId", userId);
            body.put("availableCents", availableCents);
            body.put("thresholdCents", thresholdCents);
            body.put("at", System.currentTimeMillis());
            String json = objectMapper.writeValueAsString(body);
            rabbit.convertAndSend(alertProperties.getMqExchange(), alertProperties.getMqRoutingKey(), json);
            log.info("余额预警已发 MQ alertId={} userId={}", alertId, userId);
            return true;
        } catch (Exception ex) {
            log.warn("余额预警发 MQ 失败 alertId={} msg={}", alertId, ex.getMessage());
            return false;
        }
    }
}
