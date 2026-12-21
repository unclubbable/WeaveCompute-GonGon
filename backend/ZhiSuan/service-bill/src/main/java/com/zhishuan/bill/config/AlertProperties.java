package com.zhishuan.bill.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "zhishuan.alert")
public class AlertProperties {

    /**
     * 平台默认预警阈值（分）。用户无 {@code zs_alert_pref} 自设时用本值。
     * 100 分 = 1 元，不是 100 元。
     */
    private long thresholdCents = 100L;
    /**
     * 是否在新建预警后再往 Rabbit 发事件（库外通知）。
     * 与站内 alerts HTTP 无关；默认 false。见 AlertNotifyService 类注释。
     */
    private boolean mqEnabled = false;
    /** MQ 交换机名（仅 mq-enabled=true 时有用） */
    private String mqExchange = "zhishuan.bill.alert";
    /** MQ 路由键（仅 mq-enabled=true 时有用） */
    private String mqRoutingKey = "balance.low";

    public long getThresholdCents() { return thresholdCents; }
    public void setThresholdCents(long thresholdCents) { this.thresholdCents = thresholdCents; }
    public boolean isMqEnabled() { return mqEnabled; }
    public void setMqEnabled(boolean mqEnabled) { this.mqEnabled = mqEnabled; }
    public String getMqExchange() { return mqExchange; }
    public void setMqExchange(String mqExchange) { this.mqExchange = mqExchange; }
    public String getMqRoutingKey() { return mqRoutingKey; }
    public void setMqRoutingKey(String mqRoutingKey) { this.mqRoutingKey = mqRoutingKey; }
}
