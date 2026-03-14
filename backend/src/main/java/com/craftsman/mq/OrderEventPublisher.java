package com.craftsman.mq;

import com.craftsman.entity.CustomLogistics;
import com.craftsman.entity.CustomOrder;
import com.craftsman.entity.Order;

public interface OrderEventPublisher {

    void publishMallOrderEvent(String eventType, Order order, Long operatorId, String operatorRole);

    void publishCustomOrderEvent(
            String eventType,
            CustomOrder order,
            CustomLogistics logistics,
            Long operatorId,
            String operatorRole);
}
