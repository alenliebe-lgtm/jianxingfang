package com.craftsman.mq;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.mq")
public class MqProperties {

    private boolean enabled = false;
    private String exchange = "craftsman.events.exchange";
    private String orderRoutingKey = "order.status.changed";
    private String customOrderRoutingKey = "custom.order.stage.changed";
    private String orderQueue = "craftsman.order.events.queue";
    private String customOrderQueue = "craftsman.custom.order.events.queue";
}
