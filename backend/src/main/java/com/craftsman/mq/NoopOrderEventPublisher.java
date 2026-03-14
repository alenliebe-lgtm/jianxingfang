package com.craftsman.mq;

import com.craftsman.entity.CustomLogistics;
import com.craftsman.entity.CustomOrder;
import com.craftsman.entity.Order;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(OrderEventPublisher.class)
public class NoopOrderEventPublisher implements OrderEventPublisher {

    @Override
    public void publishMallOrderEvent(String eventType, Order order, Long operatorId, String operatorRole) {
        // MQ disabled or custom publisher not configured.
    }

    @Override
    public void publishCustomOrderEvent(
            String eventType,
            CustomOrder order,
            CustomLogistics logistics,
            Long operatorId,
            String operatorRole) {
        // MQ disabled or custom publisher not configured.
    }
}
