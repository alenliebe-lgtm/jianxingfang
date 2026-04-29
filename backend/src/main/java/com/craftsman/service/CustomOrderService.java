package com.craftsman.service;

import com.craftsman.entity.CustomCommunicationLog;
import com.craftsman.entity.CustomLogistics;
import com.craftsman.entity.CustomOrder;
import com.craftsman.entity.CustomProductionLog;
import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.DesignProposal;
import com.craftsman.entity.User;
import com.craftsman.mq.OrderEventPublisher;
import com.craftsman.repository.CustomCommunicationLogRepository;
import com.craftsman.repository.CustomLogisticsRepository;
import com.craftsman.repository.CustomOrderRepository;
import com.craftsman.repository.CustomProductionLogRepository;
import com.craftsman.repository.CustomRequirementRepository;
import com.craftsman.repository.DesignProposalRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomOrderService {

    private final CustomOrderRepository orderRepository;
    private final CustomRequirementRepository requirementRepository;
    private final DesignProposalRepository proposalRepository;
    private final CustomCommunicationLogRepository communicationLogRepository;
    private final CustomProductionLogRepository productionLogRepository;
    private final CustomLogisticsRepository logisticsRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final OrderEventPublisher orderEventPublisher;

    @Transactional
    public CustomOrderDTO createOrder(Long operatorId, String role, Map<String, Object> data) {
        requireRole(role, "artisan", "admin");

        Long requirementId = longValue(data.get("requirementId"));
        if (requirementId == null) {
            throw new RuntimeException("requirementId is required");
        }

        CustomRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        Long proposalId = longValue(data.get("proposalId"));
        Long assignedArtisanId = requirement.getAssignedArtisanId();
        Long artisanId = assignedArtisanId;

        if ("artisan".equals(role) && (assignedArtisanId == null || !assignedArtisanId.equals(operatorId))) {
            throw new RuntimeException("No permission to create order for this requirement");
        }

        if (proposalId != null) {
            DesignProposal proposal = proposalRepository.findById(proposalId)
                    .orElseThrow(() -> new RuntimeException("Proposal not found"));
            if (!proposal.getRequirementId().equals(requirementId)) {
                throw new RuntimeException("Proposal does not match requirement");
            }
            if ("artisan".equals(role) && !proposal.getArtisanId().equals(operatorId)) {
                throw new RuntimeException("No permission to create order for this requirement");
            }
            if (assignedArtisanId != null && !proposal.getArtisanId().equals(assignedArtisanId)) {
                throw new RuntimeException("Proposal artisan does not match requirement");
            }
            artisanId = proposal.getArtisanId();
        }

        if (artisanId == null) {
            throw new RuntimeException("No artisan assigned to requirement");
        }

        if ("artisan".equals(role) && !artisanId.equals(operatorId)) {
            throw new RuntimeException("No permission to create order for this requirement");
        }

        CustomOrder order = CustomOrder.builder()
                .requirementId(requirementId)
                .proposalId(proposalId)
                .buyerId(requirement.getUserId())
                .artisanId(artisanId)
                .stage(CustomOrder.STAGE_COMMUNICATING)
                .subStatus(stringValue(data.get("subStatus")))
                .confirmationNotes(stringValue(data.get("confirmationNotes")))
                .confirmationDocUrl(stringValue(data.get("confirmationDocUrl")))
                .build();

        order = orderRepository.save(order);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_CREATED", order, null, operatorId, role);

        if (assignedArtisanId == null) {
            requirement.setAssignedArtisanId(artisanId);
            requirementRepository.save(requirement);
        }

        return toDTO(order, null);
    }

    @Transactional
    public CustomOrder ensureOrderForAcceptedProposal(
            DesignProposal proposal,
            CustomRequirement requirement,
            Long operatorId,
            String role) {
        if (proposal == null || requirement == null) {
            throw new RuntimeException("Proposal and requirement are required");
        }
        if (!requirement.getId().equals(proposal.getRequirementId())) {
            throw new RuntimeException("Proposal does not match requirement");
        }

        CustomOrder existingOrder = orderRepository.findFirstByRequirementIdOrderByCreatedAtDesc(requirement.getId())
                .orElse(null);
        String targetStage = mapRequirementStatusToOrderStage(requirement.getStatus());
        LocalDateTime now = LocalDateTime.now();

        if (existingOrder != null) {
            boolean changed = false;

            if (existingOrder.getProposalId() == null) {
                existingOrder.setProposalId(proposal.getId());
                changed = true;
            }
            if (!proposal.getArtisanId().equals(existingOrder.getArtisanId())) {
                existingOrder.setArtisanId(proposal.getArtisanId());
                changed = true;
            }
            if (!targetStage.equals(existingOrder.getStage())) {
                existingOrder.setStage(targetStage);
                changed = true;
            }
            changed |= applyStageTimestamps(existingOrder, targetStage, now);

            if (changed) {
                existingOrder = orderRepository.save(existingOrder);
                syncRequirementStatus(existingOrder);
            }
            return existingOrder;
        }

        CustomOrder order = CustomOrder.builder()
                .requirementId(requirement.getId())
                .proposalId(proposal.getId())
                .buyerId(requirement.getUserId())
                .artisanId(proposal.getArtisanId())
                .stage(targetStage)
                .build();
        applyStageTimestamps(order, targetStage, now);

        order = orderRepository.save(order);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_CREATED", order, null, operatorId, role);

        if (requirement.getAssignedArtisanId() == null) {
            requirement.setAssignedArtisanId(proposal.getArtisanId());
            requirementRepository.save(requirement);
        }
        syncRequirementStatus(order);
        return order;
    }

    @Transactional
    public List<CustomOrderDTO> getOrders(Long userId, String role) {
        ensureHistoricalOrders(userId, role);

        List<CustomOrder> orders;
        if ("admin".equals(role)) {
            orders = orderRepository.findAll();
        } else if ("artisan".equals(role)) {
            orders = orderRepository.findByArtisanIdOrderByCreatedAtDesc(userId);
        } else {
            orders = orderRepository.findByBuyerIdOrderByCreatedAtDesc(userId);
        }

        return orders.stream().map(order -> {
            CustomLogistics logistics = logisticsRepository.findByOrderId(order.getId()).orElse(null);
            return toDTO(order, logistics);
        }).toList();
    }

    public CustomOrderDTO getOrder(Long orderId, Long userId, String role) {
        CustomOrder order = getOrderOrThrow(orderId);
        assertCanAccess(order, userId, role);
        CustomLogistics logistics = logisticsRepository.findByOrderId(order.getId()).orElse(null);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO updateConfirmation(Long orderId, Long operatorId, String role, Map<String, Object> data) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }

        if (data.containsKey("confirmationDocUrl")) {
            order.setConfirmationDocUrl(stringValue(data.get("confirmationDocUrl")));
        }
        if (data.containsKey("confirmationNotes")) {
            order.setConfirmationNotes(stringValue(data.get("confirmationNotes")));
        }
        order = orderRepository.save(order);
        return toDTO(order, logisticsRepository.findByOrderId(orderId).orElse(null));
    }

    @Transactional
    public CustomOrderDTO signConfirmation(Long orderId, Long operatorId, String role) {
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role)) {
            if (!order.getArtisanId().equals(operatorId)) {
                throw new RuntimeException("No permission to sign this order");
            }
            order.setConfirmArtisanSigned(true);
        } else if ("consumer".equals(role)) {
            if (!order.getBuyerId().equals(operatorId)) {
                throw new RuntimeException("No permission to sign this order");
            }
            order.setConfirmBuyerSigned(true);
        } else {
            throw new RuntimeException("No permission to sign");
        }

        if (Boolean.TRUE.equals(order.getConfirmArtisanSigned())
                && Boolean.TRUE.equals(order.getConfirmBuyerSigned())
                && order.getConfirmedAt() == null) {
            order.setConfirmedAt(LocalDateTime.now());
        }

        order = orderRepository.save(order);
        return toDTO(order, logisticsRepository.findByOrderId(orderId).orElse(null));
    }

    @Transactional
    public CustomOrderDTO updateStage(Long orderId, Long operatorId, String role, Map<String, Object> data) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }

        String stage = stringValue(data.get("stage"));
        if (stage == null || stage.isBlank()) {
            throw new RuntimeException("stage is required");
        }
        validateStage(stage);
        validateStageTransition(order, stage);

        order.setStage(stage);
        if (data.containsKey("subStatus")) {
            order.setSubStatus(stringValue(data.get("subStatus")));
        }

        if (CustomOrder.STAGE_PRODUCING.equals(stage) && order.getProducingStartedAt() == null) {
            order.setProducingStartedAt(LocalDateTime.now());
        }
        if (CustomOrder.STAGE_SHIPPED.equals(stage) && order.getShippedAt() == null) {
            order.setShippedAt(LocalDateTime.now());
        }
        if (CustomOrder.STAGE_COMPLETED.equals(stage) && order.getCompletedAt() == null) {
            order.setCompletedAt(LocalDateTime.now());
        }

        order = orderRepository.save(order);
        syncRequirementStatus(order);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId).orElse(null);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_STAGE_CHANGED", order, logistics, operatorId, role);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO setQcRequired(Long orderId, Long operatorId, String role, boolean required) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }
        order.setQcRequired(required);
        if (!required) {
            order.setQcPassed(false);
        }
        order = orderRepository.save(order);
        return toDTO(order, logisticsRepository.findByOrderId(orderId).orElse(null));
    }

    @Transactional
    public CustomOrderDTO setQcPassed(Long orderId, Long operatorId, String role, boolean passed) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }
        if (!Boolean.TRUE.equals(order.getQcRequired())) {
            throw new RuntimeException("QC is not required for this order");
        }
        order.setQcPassed(passed);
        order = orderRepository.save(order);
        return toDTO(order, logisticsRepository.findByOrderId(orderId).orElse(null));
    }

    @Transactional
    public CustomOrderDTO markDelivered(Long orderId, Long operatorId, String role, Integer afterSaleDays) {
        requireRole(role, "consumer", "artisan");
        CustomOrder order = getOrderOrThrow(orderId);
        if (!order.getBuyerId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }
        if (!CustomOrder.STAGE_SHIPPED.equals(order.getStage())) {
            throw new RuntimeException("Order is not shipped");
        }
        order.setDeliveredAt(LocalDateTime.now());
        int days = afterSaleDays != null && afterSaleDays > 0 ? afterSaleDays : 7;
        order.setAfterSaleUntil(LocalDateTime.now().plusDays(days));
        order = orderRepository.save(order);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId).orElse(null);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_DELIVERED", order, logistics, operatorId, role);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO requestRefund(Long orderId, Long operatorId, String role) {
        requireRole(role, "consumer", "artisan");
        CustomOrder order = getOrderOrThrow(orderId);
        if (!order.getBuyerId().equals(operatorId)) {
            throw new RuntimeException("No permission to request refund for this order");
        }
        if (!CustomOrder.STAGE_SHIPPED.equals(order.getStage())) {
            throw new RuntimeException("Only shipped orders can be rejected for refund");
        }
        if (CustomOrder.SUB_STATUS_REFUNDED.equals(order.getSubStatus())) {
            throw new RuntimeException("Order is already refunded");
        }

        order.setSubStatus(CustomOrder.SUB_STATUS_REFUND_REQUESTED);
        order = orderRepository.save(order);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId).orElse(null);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_REFUND_REQUESTED", order, logistics, operatorId, role);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO refundOrder(Long orderId, Long operatorId, String role) {
        requireRole(role, "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if (CustomOrder.SUB_STATUS_REFUNDED.equals(order.getSubStatus())) {
            throw new RuntimeException("Order is already refunded");
        }
        if (!CustomOrder.SUB_STATUS_REFUND_REQUESTED.equals(order.getSubStatus())) {
            throw new RuntimeException("Only refund requested orders can be refunded");
        }

        order.setSubStatus(CustomOrder.SUB_STATUS_REFUNDED);
        order.setCompletedAt(LocalDateTime.now());
        order = orderRepository.save(order);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId).orElse(null);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_REFUNDED", order, logistics, operatorId, role);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO completeOrder(Long orderId, Long operatorId, String role) {
        requireRole(role, "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        order.setStage(CustomOrder.STAGE_COMPLETED);
        if (order.getCompletedAt() == null) {
            order.setCompletedAt(LocalDateTime.now());
        }
        order = orderRepository.save(order);
        syncRequirementStatus(order);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId).orElse(null);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_COMPLETED", order, logistics, operatorId, role);
        return toDTO(order, logistics);
    }

    @Transactional
    public CustomOrderDTO openAfterSale(Long orderId, Long operatorId, String role, String reason) {
        requireRole(role, "consumer", "artisan");
        CustomOrder order = getOrderOrThrow(orderId);
        if (!order.getBuyerId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }

        if (order.getAfterSaleUntil() == null || LocalDateTime.now().isAfter(order.getAfterSaleUntil())) {
            throw new RuntimeException("After-sale period has ended");
        }

        order.setStage(CustomOrder.STAGE_COMMUNICATING);
        order.setSubStatus("AFTER_SALE");
        order = orderRepository.save(order);

        if (reason != null && !reason.isBlank()) {
            CustomCommunicationLog log = CustomCommunicationLog.builder()
                    .orderId(orderId)
                    .requirementId(order.getRequirementId())
                    .senderId(operatorId)
                    .senderRole("buyer")
                    .type("system")
                    .content(reason)
                    .build();
            communicationLogRepository.save(log);
        }

        return toDTO(order, logisticsRepository.findByOrderId(orderId).orElse(null));
    }

    @Transactional
    public CommunicationLogDTO addCommunicationLog(Long orderId, Long operatorId, String role, Map<String, Object> data) {
        CustomOrder order = getOrderOrThrow(orderId);
        assertCanAccess(order, operatorId, role);

        String type = stringValue(data.getOrDefault("type", "text"));
        String content = stringValue(data.get("content"));

        CustomCommunicationLog log = CustomCommunicationLog.builder()
                .orderId(orderId)
                .requirementId(order.getRequirementId())
                .senderId(operatorId)
                .senderRole(role)
                .type(type)
                .content(content)
                .attachmentUrls(toJsonString(data.get("attachmentUrls")))
                .confirmationPoints(toJsonString(data.get("confirmationPoints")))
                .build();

        return toCommunicationDTO(communicationLogRepository.save(log));
    }

    public List<CommunicationLogDTO> getCommunicationLogs(Long orderId, Long operatorId, String role) {
        CustomOrder order = getOrderOrThrow(orderId);
        assertCanAccess(order, operatorId, role);
        return communicationLogRepository.findByOrderIdOrderByCreatedAtAsc(orderId)
                .stream().map(this::toCommunicationDTO).toList();
    }

    @Transactional
    public ProductionLogDTO addProductionLog(Long orderId, Long operatorId, String role, Map<String, Object> data) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }

        String node = stringValue(data.get("node"));
        if (node == null || node.isBlank()) {
            throw new RuntimeException("node is required");
        }

        CustomProductionLog log = CustomProductionLog.builder()
                .orderId(orderId)
                .artisanId(order.getArtisanId())
                .node(node)
                .detail(stringValue(data.get("detail")))
                .hoursSpent(bigDecimalValue(data.get("hoursSpent")))
                .materialBatch(stringValue(data.get("materialBatch")))
                .mediaUrls(toJsonString(data.get("mediaUrls")))
                .qcFlag(Boolean.TRUE.equals(data.get("qcFlag")))
                .build();

        return toProductionDTO(productionLogRepository.save(log));
    }

    public List<ProductionLogDTO> getProductionLogs(Long orderId, Long operatorId, String role) {
        CustomOrder order = getOrderOrThrow(orderId);
        assertCanAccess(order, operatorId, role);
        return productionLogRepository.findByOrderIdOrderByCreatedAtAsc(orderId)
                .stream().map(this::toProductionDTO).toList();
    }

    @Transactional
    public LogisticsDTO updateLogistics(Long orderId, Long operatorId, String role, Map<String, Object> data) {
        requireRole(role, "artisan", "admin");
        CustomOrder order = getOrderOrThrow(orderId);
        if ("artisan".equals(role) && !order.getArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this order");
        }

        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId)
                .orElseGet(() -> CustomLogistics.builder().orderId(orderId).build());

        if (data.containsKey("company")) {
            logistics.setCompany(stringValue(data.get("company")));
        }
        if (data.containsKey("trackingNo")) {
            logistics.setTrackingNo(stringValue(data.get("trackingNo")));
        }
        if (data.containsKey("latestStatus")) {
            logistics.setLatestStatus(stringValue(data.get("latestStatus")));
        }
        if (data.containsKey("latestTime")) {
            logistics.setLatestTime(LocalDateTime.parse(stringValue(data.get("latestTime"))));
        }
        if (data.containsKey("rawTrace")) {
            logistics.setRawTrace(toJsonString(data.get("rawTrace")));
        }

        logistics = logisticsRepository.save(logistics);
        orderEventPublisher.publishCustomOrderEvent("CUSTOM_ORDER_LOGISTICS_UPDATED", order, logistics, operatorId, role);
        return toLogisticsDTO(logistics);
    }

    public LogisticsDTO getLogistics(Long orderId, Long operatorId, String role) {
        CustomOrder order = getOrderOrThrow(orderId);
        assertCanAccess(order, operatorId, role);
        CustomLogistics logistics = logisticsRepository.findByOrderId(orderId)
                .orElseThrow(() -> new RuntimeException("Logistics not found"));
        return toLogisticsDTO(logistics);
    }

    private void validateStage(String stage) {
        boolean valid = CustomOrder.STAGE_COMMUNICATING.equals(stage)
                || CustomOrder.STAGE_PRODUCING.equals(stage)
                || CustomOrder.STAGE_SHIPPED.equals(stage)
                || CustomOrder.STAGE_COMPLETED.equals(stage);
        if (!valid) {
            throw new RuntimeException("Invalid stage");
        }
    }

    private void validateStageTransition(CustomOrder order, String nextStage) {
        String current = order.getStage();

        if (CustomOrder.STAGE_PRODUCING.equals(nextStage)) {
            if (!CustomOrder.STAGE_COMMUNICATING.equals(current)) {
                throw new RuntimeException("Only communicating orders can enter producing");
            }
            if (!Boolean.TRUE.equals(order.getConfirmBuyerSigned())
                    || !Boolean.TRUE.equals(order.getConfirmArtisanSigned())) {
                throw new RuntimeException("Both buyer and artisan must sign before producing");
            }
            return;
        }

        if (CustomOrder.STAGE_SHIPPED.equals(nextStage)) {
            if (!CustomOrder.STAGE_PRODUCING.equals(current) && !CustomOrder.STAGE_COMMUNICATING.equals(current)) {
                throw new RuntimeException("Only communicating or producing orders can be shipped");
            }
            if (Boolean.TRUE.equals(order.getQcRequired()) && !Boolean.TRUE.equals(order.getQcPassed())) {
                throw new RuntimeException("QC must pass before shipping");
            }
            return;
        }

        if (CustomOrder.STAGE_COMPLETED.equals(nextStage)) {
            if (!CustomOrder.STAGE_SHIPPED.equals(current)) {
                throw new RuntimeException("Only shipped orders can be completed");
            }
        }
    }

    private void syncRequirementStatus(CustomOrder order) {
        CustomRequirement requirement = requirementRepository.findById(order.getRequirementId()).orElse(null);
        if (requirement == null) {
            return;
        }
        if (CustomOrder.STAGE_PRODUCING.equals(order.getStage())) {
            requirement.setStatus(CustomRequirement.STATUS_PRODUCING);
        } else if (CustomOrder.STAGE_SHIPPED.equals(order.getStage())) {
            requirement.setStatus(CustomRequirement.STATUS_SHIPPED);
        } else if (CustomOrder.STAGE_COMPLETED.equals(order.getStage())) {
            requirement.setStatus(CustomRequirement.STATUS_COMPLETED);
        }
        requirementRepository.save(requirement);
    }

    private void ensureHistoricalOrders(Long userId, String role) {
        List<CustomRequirement> requirements;
        if ("admin".equals(role)) {
            requirements = requirementRepository.findAllByOrderByCreatedAtDesc();
        } else if ("artisan".equals(role)) {
            requirements = requirementRepository.findByAssignedArtisanIdOrderByCreatedAtDesc(userId);
        } else {
            requirements = requirementRepository.findByUserIdOrderByCreatedAtDesc(userId);
        }

        for (CustomRequirement requirement : requirements) {
            if (orderRepository.existsByRequirementId(requirement.getId())) {
                continue;
            }

            DesignProposal acceptedProposal = proposalRepository.findByRequirementIdOrderByCreatedAtDesc(requirement.getId())
                    .stream()
                    .filter(proposal -> DesignProposal.STATUS_ACCEPTED.equals(proposal.getStatus()))
                    .findFirst()
                    .orElse(null);

            if (acceptedProposal != null) {
                ensureOrderForAcceptedProposal(acceptedProposal, requirement, requirement.getUserId(), "system");
            }
        }
    }

    private String mapRequirementStatusToOrderStage(String requirementStatus) {
        if (CustomRequirement.STATUS_SHIPPED.equals(requirementStatus)) {
            return CustomOrder.STAGE_SHIPPED;
        }
        if (CustomRequirement.STATUS_COMPLETED.equals(requirementStatus)) {
            return CustomOrder.STAGE_COMPLETED;
        }
        if (CustomRequirement.STATUS_PRODUCING.equals(requirementStatus)
                || CustomRequirement.STATUS_LOCKED.equals(requirementStatus)) {
            return CustomOrder.STAGE_PRODUCING;
        }
        return CustomOrder.STAGE_COMMUNICATING;
    }

    private boolean applyStageTimestamps(CustomOrder order, String stage, LocalDateTime now) {
        boolean changed = false;
        if (CustomOrder.STAGE_PRODUCING.equals(stage) && order.getProducingStartedAt() == null) {
            order.setProducingStartedAt(now);
            changed = true;
        }
        if (CustomOrder.STAGE_SHIPPED.equals(stage)) {
            if (order.getProducingStartedAt() == null) {
                order.setProducingStartedAt(now);
                changed = true;
            }
            if (order.getShippedAt() == null) {
                order.setShippedAt(now);
                changed = true;
            }
        }
        if (CustomOrder.STAGE_COMPLETED.equals(stage)) {
            if (order.getProducingStartedAt() == null) {
                order.setProducingStartedAt(now);
                changed = true;
            }
            if (order.getShippedAt() == null) {
                order.setShippedAt(now);
                changed = true;
            }
            if (order.getCompletedAt() == null) {
                order.setCompletedAt(now);
                changed = true;
            }
        }
        return changed;
    }

    private void assertCanAccess(CustomOrder order, Long userId, String role) {
        if ("admin".equals(role)) {
            return;
        }
        if ("artisan".equals(role) && order.getArtisanId().equals(userId)) {
            return;
        }
        if (("consumer".equals(role) || "artisan".equals(role)) && order.getBuyerId().equals(userId)) {
            return;
        }
        throw new RuntimeException("No permission to access this order");
    }

    private void requireRole(String actualRole, String... expected) {
        for (String role : expected) {
            if (role.equals(actualRole)) {
                return;
            }
        }
        throw new RuntimeException("No permission for this operation");
    }

    private CustomOrder getOrderOrThrow(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new RuntimeException("Order not found"));
    }

    private CustomOrderDTO toDTO(CustomOrder order, CustomLogistics logistics) {
        CustomRequirement requirement = requirementRepository.findById(order.getRequirementId()).orElse(null);
        DesignProposal proposal = order.getProposalId() != null
                ? proposalRepository.findById(order.getProposalId()).orElse(null)
                : null;
        User buyer = userRepository.findById(order.getBuyerId()).orElse(null);
        User artisan = userRepository.findById(order.getArtisanId()).orElse(null);

        return CustomOrderDTO.builder()
                .id(order.getId().toString())
                .requirementId(order.getRequirementId().toString())
                .proposalId(order.getProposalId() != null ? order.getProposalId().toString() : null)
                .buyerId(order.getBuyerId().toString())
                .artisanId(order.getArtisanId().toString())
                .requirementTitle(requirement != null ? requirement.getTitle() : null)
                .requirementDescription(requirement != null ? requirement.getDescription() : null)
                .budgetMin(requirement != null ? requirement.getBudgetMin() : null)
                .budgetMax(requirement != null ? requirement.getBudgetMax() : null)
                .quotedPrice(proposal != null ? proposal.getPrice() : null)
                .buyerName(resolveDisplayName(buyer))
                .buyerMobileMasked(maskMobile(buyer != null ? buyer.getMobile() : null))
                .artisanName(resolveDisplayName(artisan))
                .stage(order.getStage())
                .subStatus(order.getSubStatus())
                .confirmationDocUrl(order.getConfirmationDocUrl())
                .confirmationNotes(order.getConfirmationNotes())
                .confirmBuyerSigned(Boolean.TRUE.equals(order.getConfirmBuyerSigned()))
                .confirmArtisanSigned(Boolean.TRUE.equals(order.getConfirmArtisanSigned()))
                .confirmedAt(toEpoch(order.getConfirmedAt()))
                .qcRequired(Boolean.TRUE.equals(order.getQcRequired()))
                .qcPassed(Boolean.TRUE.equals(order.getQcPassed()))
                .producingStartedAt(toEpoch(order.getProducingStartedAt()))
                .shippedAt(toEpoch(order.getShippedAt()))
                .deliveredAt(toEpoch(order.getDeliveredAt()))
                .completedAt(toEpoch(order.getCompletedAt()))
                .afterSaleUntil(toEpoch(order.getAfterSaleUntil()))
                .createdAt(toEpoch(order.getCreatedAt()))
                .updatedAt(toEpoch(order.getUpdatedAt()))
                .logistics(logistics != null ? toLogisticsDTO(logistics) : null)
                .build();
    }

    private String resolveDisplayName(User user) {
        if (user == null) {
            return null;
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        return user.getUsername();
    }

    private String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return mobile == null ? "" : mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }

    private CommunicationLogDTO toCommunicationDTO(CustomCommunicationLog log) {
        return CommunicationLogDTO.builder()
                .id(log.getId().toString())
                .orderId(log.getOrderId().toString())
                .requirementId(log.getRequirementId() != null ? log.getRequirementId().toString() : null)
                .senderId(log.getSenderId().toString())
                .senderRole(log.getSenderRole())
                .type(log.getType())
                .content(log.getContent())
                .attachmentUrls(fromJson(log.getAttachmentUrls()))
                .confirmationPoints(fromJson(log.getConfirmationPoints()))
                .createdAt(toEpoch(log.getCreatedAt()))
                .build();
    }

    private ProductionLogDTO toProductionDTO(CustomProductionLog log) {
        return ProductionLogDTO.builder()
                .id(log.getId().toString())
                .orderId(log.getOrderId().toString())
                .artisanId(log.getArtisanId().toString())
                .node(log.getNode())
                .detail(log.getDetail())
                .hoursSpent(log.getHoursSpent())
                .materialBatch(log.getMaterialBatch())
                .mediaUrls(fromJson(log.getMediaUrls()))
                .qcFlag(Boolean.TRUE.equals(log.getQcFlag()))
                .createdAt(toEpoch(log.getCreatedAt()))
                .build();
    }

    private LogisticsDTO toLogisticsDTO(CustomLogistics logistics) {
        return LogisticsDTO.builder()
                .id(logistics.getId() != null ? logistics.getId().toString() : null)
                .orderId(logistics.getOrderId().toString())
                .company(logistics.getCompany())
                .trackingNo(logistics.getTrackingNo())
                .latestStatus(logistics.getLatestStatus())
                .latestTime(toEpoch(logistics.getLatestTime()))
                .rawTrace(fromJson(logistics.getRawTrace()))
                .build();
    }

    private Long toEpoch(LocalDateTime time) {
        if (time == null) return null;
        return time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    private Long longValue(Object value) {
        if (value == null) return null;
        return Long.valueOf(value.toString());
    }

    private BigDecimal bigDecimalValue(Object value) {
        if (value == null) return null;
        return new BigDecimal(value.toString());
    }

    private String toJsonString(Object value) {
        if (value == null) return null;
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return null;
        }
    }

    private Object fromJson(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, Object.class);
        } catch (Exception e) {
            return json;
        }
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CustomOrderDTO {
        private String id;
        private String requirementId;
        private String proposalId;
        private String buyerId;
        private String artisanId;
        private String requirementTitle;
        private String requirementDescription;
        private BigDecimal budgetMin;
        private BigDecimal budgetMax;
        private BigDecimal quotedPrice;
        private String buyerName;
        private String buyerMobileMasked;
        private String artisanName;
        private String stage;
        private String subStatus;
        private String confirmationDocUrl;
        private String confirmationNotes;
        private boolean confirmBuyerSigned;
        private boolean confirmArtisanSigned;
        private Long confirmedAt;
        private boolean qcRequired;
        private boolean qcPassed;
        private Long producingStartedAt;
        private Long shippedAt;
        private Long deliveredAt;
        private Long completedAt;
        private Long afterSaleUntil;
        private Long createdAt;
        private Long updatedAt;
        private LogisticsDTO logistics;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CommunicationLogDTO {
        private String id;
        private String orderId;
        private String requirementId;
        private String senderId;
        private String senderRole;
        private String type;
        private String content;
        private Object attachmentUrls;
        private Object confirmationPoints;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ProductionLogDTO {
        private String id;
        private String orderId;
        private String artisanId;
        private String node;
        private String detail;
        private BigDecimal hoursSpent;
        private String materialBatch;
        private Object mediaUrls;
        private boolean qcFlag;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class LogisticsDTO {
        private String id;
        private String orderId;
        private String company;
        private String trackingNo;
        private String latestStatus;
        private Long latestTime;
        private Object rawTrace;
    }
}
