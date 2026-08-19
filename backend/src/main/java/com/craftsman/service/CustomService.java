package com.craftsman.service;

import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.DesignProposal;
import com.craftsman.repository.CustomRequirementRepository;
import com.craftsman.repository.DesignProposalRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomService {

    private final CustomRequirementRepository requirementRepository;
    private final DesignProposalRepository proposalRepository;
    private final ChatService chatService;
    private final ArtisanMatchService artisanMatchService;
    private final ObjectMapper objectMapper;

    @Transactional
    public CustomRequirement submitRequest(Long userId, Map<String, Object> data) {
        String description = stringValue(data.get("description"));
        if (description == null || description.isBlank()) {
            throw new RuntimeException("description is required");
        }

        CustomRequirement requirement = CustomRequirement.builder()
                .userId(userId)
                .title(stringValue(data.getOrDefault("title", generateTitle(description))))
                .description(description)
                .categoryId(data.get("categoryId") != null ? Long.valueOf(data.get("categoryId").toString()) : null)
                .budgetMin(new BigDecimal(data.get("budgetMin").toString()))
                .budgetMax(new BigDecimal(data.get("budgetMax").toString()))
                .expectedDeadline(LocalDate.parse(data.get("deadline").toString()))
                .status(CustomRequirement.STATUS_COMMUNICATING)
                .build();

        if (data.containsKey("visitorInfo")) {
            try {
                requirement.setVisitorInfo(objectMapper.writeValueAsString(data.get("visitorInfo")));
            } catch (Exception ignored) {
            }
        }

        Long matchedArtisanId = null;
        try {
            ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement.getDescription());
            if (result.getMatches() != null && !result.getMatches().isEmpty()) {
                List<Long> candidateIds = result.getMatches().stream()
                        .map(ArtisanMatchService.ArtisanMatchDTO::getArtisanId)
                        .toList();
                matchedArtisanId = candidateIds.stream()
                        .min(Comparator.comparingLong(id -> requirementRepository.countByAssignedArtisanId(id)))
                        .orElse(candidateIds.get(0));
                requirement.setAssignedArtisanId(matchedArtisanId);
            }
        } catch (Exception ignored) {
        }

        CustomRequirement savedReq = requirementRepository.save(requirement);

        if (matchedArtisanId != null) {
            chatService.sendTextMessage(
                    savedReq.getId(),
                    matchedArtisanId,
                    userId,
                    "[System] An artisan has been matched to your requirement. You can start chatting now.");
        }

        return savedReq;
    }

    private String generateTitle(String description) {
        if (description == null || description.isBlank()) {
            return "New requirement";
        }
        return description.length() > 20 ? description.substring(0, 20) + "..." : description;
    }

    public List<CustomRequestDTO> getRequests(Long userId, String role) {
        List<CustomRequirement> requirements;

        if ("artisan".equals(role)) {
            requirements = requirementRepository.findByAssignedArtisanIdOrderByCreatedAtDesc(userId);
        } else {
            requirements = requirementRepository.findByUserIdOrderByCreatedAtDesc(userId);
        }

        return requirements.stream().map(this::toDTO).toList();
    }

    @Transactional
    public void updateStatus(Long id, String status) {
        validateStatus(status);
        CustomRequirement requirement = requirementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));
        requirement.setStatus(status);
        requirementRepository.save(requirement);
    }

    @Transactional
    public void updateStatusByOperator(Long id, String status, Long operatorId, String operatorRole) {
        validateStatus(status);

        CustomRequirement requirement = requirementRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if ("admin".equals(operatorRole)) {
            requirement.setStatus(status);
            requirementRepository.save(requirement);
            return;
        }

        if (!"artisan".equals(operatorRole)) {
            throw new RuntimeException("No permission to update requirement status");
        }

        if (requirement.getAssignedArtisanId() == null || !requirement.getAssignedArtisanId().equals(operatorId)) {
            throw new RuntimeException("No permission to update this requirement");
        }

        requirement.setStatus(status);
        requirementRepository.save(requirement);
    }

    private void validateStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new RuntimeException("status is required");
        }
        boolean valid = CustomRequirement.STATUS_INIT.equals(status)
                || CustomRequirement.STATUS_COMMUNICATING.equals(status)
                || CustomRequirement.STATUS_LOCKED.equals(status)
                || CustomRequirement.STATUS_PRODUCING.equals(status)
                || CustomRequirement.STATUS_SHIPPED.equals(status)
                || CustomRequirement.STATUS_COMPLETED.equals(status)
                || CustomRequirement.STATUS_CANCELLED.equals(status);
        if (!valid) {
            throw new RuntimeException("Invalid requirement status");
        }
    }

    @Transactional
    public ProposalDTO createProposal(Long requirementId, Long artisanId, Map<String, Object> data) {
        CustomRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if (requirement.getAssignedArtisanId() == null
                || !requirement.getAssignedArtisanId().equals(artisanId)) {
            throw new RuntimeException("无权访问该需求");
        }

        if (data.get("title") == null || data.get("price") == null) {
            throw new RuntimeException("title and price are required");
        }

        DesignProposal proposal = DesignProposal.builder()
                .requirementId(requirementId)
                .artisanId(artisanId)
                .title(data.get("title").toString())
                .description(stringValue(data.getOrDefault("description", "")))
                .price(new BigDecimal(data.get("price").toString()))
                .estimatedDays(data.get("estimatedDays") != null
                        ? Integer.valueOf(data.get("estimatedDays").toString())
                        : null)
                .status(DesignProposal.STATUS_PENDING)
                .build();

        if (data.containsKey("designImages")) {
            try {
                proposal.setDesignImages(objectMapper.writeValueAsString(data.get("designImages")));
            } catch (Exception ignored) {
            }
        }

        proposal = proposalRepository.save(proposal);

        chatService.sendProposalNotification(
                requirementId,
                artisanId,
                artisanId,
                proposal.getId(),
                proposal.getTitle());

        return toProposalDTO(proposal);
    }

    public List<ProposalDTO> getProposals(Long requirementId, Long artisanId) {
        if (artisanId != null) {
            return proposalRepository.findByRequirementIdAndArtisanIdOrderByCreatedAtDesc(requirementId, artisanId)
                    .stream().map(this::toProposalDTO).toList();
        }
        return proposalRepository.findByRequirementIdOrderByCreatedAtDesc(requirementId)
                .stream().map(this::toProposalDTO).toList();
    }

    @Transactional
    public void acceptProposal(Long proposalId, Long operatorId, String role) {
        requireRole(role, "consumer", "admin");

        DesignProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new RuntimeException("Proposal not found"));
        CustomRequirement req = requirementRepository.findById(proposal.getRequirementId())
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if ("consumer".equals(role) && !req.getUserId().equals(operatorId)) {
            throw new RuntimeException("无权访问该需求");
        }

        if (!DesignProposal.STATUS_PENDING.equals(proposal.getStatus())) {
            throw new RuntimeException("Proposal status is not pending");
        }

        proposal.setStatus(DesignProposal.STATUS_ACCEPTED);
        proposalRepository.save(proposal);

        updateStatus(proposal.getRequirementId(), CustomRequirement.STATUS_PRODUCING);

        Long senderId = req.getUserId();

        chatService.sendTextMessage(
                proposal.getRequirementId(),
                proposal.getArtisanId(),
                senderId,
                "[System] Proposal accepted: " + proposal.getTitle());
    }

    @Transactional
    public void rejectProposal(Long proposalId, Long operatorId, String role) {
        requireRole(role, "consumer", "admin");

        DesignProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new RuntimeException("Proposal not found"));
        CustomRequirement req = requirementRepository.findById(proposal.getRequirementId())
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if ("consumer".equals(role) && !req.getUserId().equals(operatorId)) {
            throw new RuntimeException("无权访问该需求");
        }

        if (!DesignProposal.STATUS_PENDING.equals(proposal.getStatus())) {
            throw new RuntimeException("Proposal status is not pending");
        }

        proposal.setStatus(DesignProposal.STATUS_REJECTED);
        proposalRepository.save(proposal);

        Long senderId = req.getUserId();

        chatService.sendTextMessage(
                proposal.getRequirementId(),
                proposal.getArtisanId(),
                senderId,
                "[System] Proposal rejected, please revise: " + proposal.getTitle());
    }

    private void requireRole(String actualRole, String... expected) {
        for (String role : expected) {
            if (role.equals(actualRole)) {
                return;
            }
        }
        throw new RuntimeException("No permission for this operation");
    }

    private CustomRequestDTO toDTO(CustomRequirement req) {
        VisitorInfo visitorInfo = null;
        if (req.getVisitorInfo() != null) {
            try {
                visitorInfo = objectMapper.readValue(req.getVisitorInfo(), VisitorInfo.class);
            } catch (Exception ignored) {
            }
        }

        return CustomRequestDTO.builder()
                .id(req.getId().toString())
                .title(req.getTitle())
                .description(req.getDescription())
                .budgetMin(req.getBudgetMin() != null ? req.getBudgetMin().toString() : "0")
                .budgetMax(req.getBudgetMax() != null ? req.getBudgetMax().toString() : "0")
                .deadline(req.getExpectedDeadline() != null ? req.getExpectedDeadline().toString() : "")
                .status(mapStatus(req.getStatus()))
                .assignedArtisanId(req.getAssignedArtisanId() != null ? req.getAssignedArtisanId().toString() : null)
                .visitorInfo(visitorInfo)
                .createdAt(req.getCreatedAt() != null
                        ? req.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .build();
    }

    private ProposalDTO toProposalDTO(DesignProposal p) {
        return ProposalDTO.builder()
                .id(p.getId().toString())
                .requirementId(p.getRequirementId().toString())
                .artisanId(p.getArtisanId().toString())
                .title(p.getTitle())
                .description(p.getDescription())
                .price(p.getPrice() != null ? p.getPrice().doubleValue() : 0)
                .estimatedDays(p.getEstimatedDays() != null ? p.getEstimatedDays() : 0)
                .status(p.getStatus())
                .createdAt(p.getCreatedAt() != null
                        ? p.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .build();
    }

    private String mapStatus(String status) {
        return switch (status) {
            case CustomRequirement.STATUS_COMMUNICATING, CustomRequirement.STATUS_INIT -> "communicating";
            case CustomRequirement.STATUS_PRODUCING, CustomRequirement.STATUS_LOCKED -> "producing";
            case CustomRequirement.STATUS_SHIPPED -> "shipped";
            case CustomRequirement.STATUS_COMPLETED -> "completed";
            default -> "communicating";
        };
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class CustomRequestDTO {
        private String id;
        private String title;
        private String description;
        private String budgetMin;
        private String budgetMax;
        private String deadline;
        private String status;
        private String assignedArtisanId;
        private VisitorInfo visitorInfo;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ProposalDTO {
        private String id;
        private String requirementId;
        private String artisanId;
        private String title;
        private String description;
        private double price;
        private int estimatedDays;
        private String status;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class VisitorInfo {
        private String name;
        private String contact;
    }
}
