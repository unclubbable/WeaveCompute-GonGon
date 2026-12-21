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
 * 余额预警的「库外通知」出口（可选）。
 * <p>
 * 真相源是表 {@code zs_balance_alert}；站内列表 / ack / 用户阈值接口只读写库，<b>不经过本类、不依赖 MQ</b>。
 * 本类仅在「新建一条未处理预警」之后，若 {@code zhishuan.alert.mq-enabled=true}，再往 Rabbit
 * 发一条 {@code BALANCE_LOW} 事件，供以后短信/邮件/其它服务订阅。当前仓库无消费者；默认关闭。
 * 发送失败只记日志并返回 false，不回滚已插入的预警行，也不拖垮扣费主链路。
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
            log.info("余额预警站内已记 alertId={} userId={} available={} threshold={}（MQ 未开启，属预期）",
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
