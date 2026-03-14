package com.craftsman.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
public class OrderEventConsumer {

    @RabbitListener(queues = "${app.mq.order-queue}")
    public void consumeMallOrderEvent(OrderEventMessage message) {
        // TODO: plug notification service / analytics / audit logging here.
        log.info("Consumed mall order event: eventType={}, orderId={}, status={}",
                message.getEventType(), message.getAggregateId(), message.getStatus());
    }

    @RabbitListener(queues = "${app.mq.custom-order-queue}")
    public void consumeCustomOrderEvent(OrderEventMessage message) {
        // TODO: plug notification service / logistics sync / CRM integration here.
        log.info("Consumed custom order event: eventType={}, orderId={}, status={}",
                message.getEventType(), message.getAggregateId(), message.getStatus());
    }
}
