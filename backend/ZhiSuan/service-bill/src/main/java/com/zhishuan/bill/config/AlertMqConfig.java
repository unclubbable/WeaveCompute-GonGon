package com.zhishuan.bill.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 仅在 {@code zhishuan.alert.mq-enabled=true} 时装配 Rabbit 连接。
 * <p>
 * 用途见 {@link com.zhishuan.bill.service.AlertNotifyService}：可选外发，不是站内预警存储。
 * 本机 Rabbit 账号未配通时务必保持 false，否则可能影响启动或无意义报错。
 */
@Configuration
@ConditionalOnProperty(prefix = "zhishuan.alert", name = "mq-enabled", havingValue = "true")
public class AlertMqConfig {

    @Bean
    public ConnectionFactory alertRabbitConnectionFactory(
            @Value("${spring.rabbitmq.host:192.168.220.131}") String host,
            @Value("${spring.rabbitmq.port:5672}") int port,
            @Value("${spring.rabbitmq.username:admin}") String username,
            @Value("${spring.rabbitmq.password:CHANGE_ME}") String password,
            @Value("${spring.rabbitmq.virtual-host:/}") String virtualHost) {
        CachingConnectionFactory factory = new CachingConnectionFactory(host, port);
        factory.setUsername(username);
        factory.setPassword(password);
        factory.setVirtualHost(virtualHost);
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory alertRabbitConnectionFactory) {
        return new RabbitTemplate(alertRabbitConnectionFactory);
    }

    @Bean
    public TopicExchange billAlertExchange(AlertProperties alertProperties) {
        return new TopicExchange(alertProperties.getMqExchange(), true, false);
    }
}
