package com.craftsman.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderEventMessage {

    private String eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String status;
    private Long operatorId;
    private String operatorRole;
    private Long occurredAt;
    private Map<String, Object> payload;
}
