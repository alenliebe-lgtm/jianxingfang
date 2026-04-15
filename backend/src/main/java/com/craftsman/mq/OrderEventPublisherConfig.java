package com.craftsman.mq;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 确保 OrderEventPublisher 在 MQ 禁用时也有可用实现（NoopOrderEventPublisher）。
 * 当 app.mq.enabled=true 时，RabbitOrderEventPublisher 会注册；否则使用本配置提供的 Noop 实现。
 */
@Configuration
public class OrderEventPublisherConfig {

    @Bean
    @ConditionalOnMissingBean(OrderEventPublisher.class)
    public OrderEventPublisher orderEventPublisher() {
        return new NoopOrderEventPublisher();
    }
}
