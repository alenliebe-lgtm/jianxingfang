package com.craftsman.mq;

import com.craftsman.entity.CustomLogistics;
import com.craftsman.entity.CustomOrder;
import com.craftsman.entity.Order;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.mq", name = "enabled", havingValue = "true")
public class RabbitOrderEventPublisher implements OrderEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final MqProperties mqProperties;

    @Override
    public void publishMallOrderEvent(String eventType, Order order, Long operatorId, String operatorRole) {
        OrderEventMessage message = OrderEventMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("MALL_ORDER")
                .aggregateId(order.getId().toString())
                .status(order.getStatus())
                .operatorId(operatorId)
                .operatorRole(operatorRole)
                .occurredAt(System.currentTimeMillis())
                .payload(buildMallPayload(order))
                .build();

        send(mqProperties.getOrderRoutingKey(), message);
    }

    @Override
    public void publishCustomOrderEvent(
            String eventType,
            CustomOrder order,
            CustomLogistics logistics,
            Long operatorId,
            String operatorRole) {
        OrderEventMessage message = OrderEventMessage.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .aggregateType("CUSTOM_ORDER")
                .aggregateId(order.getId().toString())
                .status(order.getStage())
                .operatorId(operatorId)
                .operatorRole(operatorRole)
                .occurredAt(System.currentTimeMillis())
                .payload(buildCustomPayload(order, logistics))
                .build();

        send(mqProperties.getCustomOrderRoutingKey(), message);
    }

    private void send(String routingKey, OrderEventMessage message) {
        try {
            rabbitTemplate.convertAndSend(mqProperties.getExchange(), routingKey, message);
        } catch (Exception e) {
            // Keep order transaction safe: MQ failures should not break core order flow.
            log.error("Failed to publish order event. eventType={}, aggregateType={}, aggregateId={}",
                    message.getEventType(), message.getAggregateType(), message.getAggregateId(), e);
        }
    }

    private Map<String, Object> buildMallPayload(Order order) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderNo", order.getOrderNo());
        payload.put("userId", order.getUserId());
        payload.put("totalAmount", order.getTotalAmount());
        payload.put("paymentMethod", order.getPaymentMethod());
        payload.put("paymentTime", toEpoch(order.getPaymentTime()));
        payload.put("shippedAt", toEpoch(order.getShippedAt()));
        payload.put("completedAt", toEpoch(order.getCompletedAt()));
        payload.put("refundedAt", toEpoch(order.getRefundedAt()));
        payload.put("logisticsCompany", order.getLogisticsCompany());
        payload.put("trackingNo", order.getTrackingNo());
        return payload;
    }

    private Map<String, Object> buildCustomPayload(CustomOrder order, CustomLogistics logistics) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("requirementId", order.getRequirementId());
        payload.put("proposalId", order.getProposalId());
        payload.put("buyerId", order.getBuyerId());
        payload.put("artisanId", order.getArtisanId());
        payload.put("subStatus", order.getSubStatus());
        payload.put("qcRequired", order.getQcRequired());
        payload.put("qcPassed", order.getQcPassed());
        payload.put("producingStartedAt", toEpoch(order.getProducingStartedAt()));
        payload.put("shippedAt", toEpoch(order.getShippedAt()));
        payload.put("deliveredAt", toEpoch(order.getDeliveredAt()));
        payload.put("completedAt", toEpoch(order.getCompletedAt()));

        if (logistics != null) {
            payload.put("logisticsCompany", logistics.getCompany());
            payload.put("trackingNo", logistics.getTrackingNo());
            payload.put("logisticsLatestStatus", logistics.getLatestStatus());
            payload.put("logisticsLatestTime", toEpoch(logistics.getLatestTime()));
        }
        return payload;
    }

    private Long toEpoch(LocalDateTime time) {
        return time != null
                ? time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : null;
    }
}
