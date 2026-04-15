package com.craftsman.mq;

import com.craftsman.entity.CustomLogistics;
import com.craftsman.entity.CustomOrder;
import com.craftsman.entity.Order;
/**
 * 由 OrderEventPublisherConfig 在 MQ 禁用时注册为 Bean，此处不再使用 @Component。
 */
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
