package com.craftsman.service;

import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.DesignProposal;
import com.craftsman.entity.User;
import com.craftsman.repository.CustomRequirementRepository;
import com.craftsman.repository.DesignProposalRepository;
import com.craftsman.repository.UserRepository;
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
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CustomService {

    private final CustomRequirementRepository requirementRepository;
    private final DesignProposalRepository proposalRepository;
    private final CustomOrderService customOrderService;
    private final ChatService chatService;
    private final ArtisanMatchService artisanMatchService;
    private final UserRepository userRepository;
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

        Long matchedArtisanId = parseLongValue(data.get("preferredArtisanId"));
        if (matchedArtisanId != null) {
            User preferredArtisan = userRepository.findById(matchedArtisanId)
                    .filter(User::isArtisan)
                    .orElseThrow(() -> new RuntimeException("Preferred artisan not found"));
            requirement.setAssignedArtisanId(preferredArtisan.getId());
            requirement.setStatus(CustomRequirement.STATUS_COMMUNICATING);
        } else {
            try {
                ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement.getDescription());
                if (result.getMatches() != null && !result.getMatches().isEmpty()) {
                    List<Long> candidateIds = result.getMatches().stream()
                            .map(ArtisanMatchService.ArtisanMatchDTO::getArtisanId)
                            .toList();
                    matchedArtisanId = candidateIds.stream()
                            .min(Comparator.comparingLong(id -> requirementRepository.countByAssignedArtisanId(id)))
                            .orElse(candidateIds.get(0));

                    // Auto assignment keeps the new request visible in the artisan workbench immediately.
                    requirement.setAssignedArtisanId(matchedArtisanId);
                    requirement.setStatus(CustomRequirement.STATUS_COMMUNICATING);
                    requirement.setInvitedArtisanId(null);
                }
            } catch (Exception ignored) {
            }
        }

        CustomRequirement savedReq = requirementRepository.save(requirement);

        // 发送邀请通知给匠人
        if (matchedArtisanId != null && data.containsKey("preferredArtisanId")) {
            // 指定匠人的情况，直接进入沟通
            chatService.sendTextMessage(
                    savedReq.getId(),
                    matchedArtisanId,
                    userId,
                    "[系统] 您的请求已发送给选定的匠人，现在可以开始聊天了。");
        } else if (matchedArtisanId != null) {
            // 系统匹配的情况，发送邀请通知
            chatService.sendTextMessage(
                    savedReq.getId(),
                    matchedArtisanId,
                    userId,
                    "[系统] 平台已根据需求内容智能推荐并分配给这位匠人，可以开始沟通细节。");
        }

        return savedReq;
    }

    public SubmissionResultDTO buildSubmissionResult(CustomRequirement requirement) {
        return SubmissionResultDTO.builder()
                .id(requirement.getId().toString())
                .request(toDTO(requirement))
                .assignedArtisan(resolveAssignedArtisan(requirement)
                        .map(this::toAssignedArtisanDTO)
                        .orElse(null))
                .build();
    }

    private String generateTitle(String description) {
        if (description == null || description.isBlank()) {
            return "新需求";
        }
        return description.length() > 20 ? description.substring(0, 20) + "..." : description;
    }

    private Long parseLongValue(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        return Long.valueOf(text);
    }

    public List<CustomRequestDTO> getRequests(Long userId, String role) {
        List<CustomRequirement> requirements;

        if ("artisan".equals(role)) {
            requirements = requirementRepository.findByUserIdOrAssignedArtisanIdOrderByCreatedAtDesc(userId, userId);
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
                || CustomRequirement.STATUS_ARTISAN_INVITED.equals(status)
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
        requireRole(role, "consumer", "artisan", "admin");

        DesignProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new RuntimeException("Proposal not found"));
        CustomRequirement req = requirementRepository.findById(proposal.getRequirementId())
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if (!"admin".equals(role) && !req.getUserId().equals(operatorId)) {
            throw new RuntimeException("无权访问该需求");
        }

        if (!DesignProposal.STATUS_PENDING.equals(proposal.getStatus())) {
            throw new RuntimeException("Proposal status is not pending");
        }

        proposal.setStatus(DesignProposal.STATUS_ACCEPTED);
        proposalRepository.save(proposal);

        req.setStatus(CustomRequirement.STATUS_PRODUCING);
        requirementRepository.save(req);
        customOrderService.ensureOrderForAcceptedProposal(proposal, req, operatorId, role);

        Long senderId = req.getUserId();

        chatService.sendTextMessage(
                proposal.getRequirementId(),
                proposal.getArtisanId(),
                senderId,
                "[系统] 提案已接受：" + proposal.getTitle());
    }

    @Transactional
    public void rejectProposal(Long proposalId, Long operatorId, String role) {
        requireRole(role, "consumer", "artisan", "admin");

        DesignProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new RuntimeException("Proposal not found"));
        CustomRequirement req = requirementRepository.findById(proposal.getRequirementId())
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if (!"admin".equals(role) && !req.getUserId().equals(operatorId)) {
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
                "[系统] 提案已拒绝，请修改：" + proposal.getTitle());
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

        AssignedArtisanDTO assignedArtisan = resolveAssignedArtisan(req)
                .map(this::toAssignedArtisanDTO)
                .orElse(null);

        return CustomRequestDTO.builder()
                .id(req.getId().toString())
                .title(req.getTitle())
                .description(req.getDescription())
                .budgetMin(req.getBudgetMin() != null ? req.getBudgetMin().toString() : "0")
                .budgetMax(req.getBudgetMax() != null ? req.getBudgetMax().toString() : "0")
                .deadline(req.getExpectedDeadline() != null ? req.getExpectedDeadline().toString() : "")
                .status(mapStatus(req.getStatus()))
                .visitorInfo(visitorInfo)
                .assignedArtisanId(assignedArtisan != null ? assignedArtisan.getId() : null)
                .assignedArtisanName(assignedArtisan != null ? assignedArtisan.getName() : null)
                .assignedArtisanAvatar(assignedArtisan != null ? assignedArtisan.getAvatar() : null)
                .createdAt(req.getCreatedAt() != null
                        ? req.getCreatedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        : System.currentTimeMillis())
                .build();
    }

    private Optional<User> resolveAssignedArtisan(CustomRequirement requirement) {
        Long artisanId = requirement.getAssignedArtisanId() != null
                ? requirement.getAssignedArtisanId()
                : requirement.getInvitedArtisanId();
        if (artisanId == null) {
            return Optional.empty();
        }
        return userRepository.findById(artisanId).filter(User::isArtisan);
    }

    private AssignedArtisanDTO toAssignedArtisanDTO(User artisan) {
        return AssignedArtisanDTO.builder()
                .id(artisan.getId().toString())
                .name(artisan.getNickname() != null && !artisan.getNickname().isBlank()
                        ? artisan.getNickname()
                        : artisan.getUsername())
                .avatar(artisan.getAvatar())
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

    /**
     * 匠人接受定制需求邀请
     */
    @Transactional
    public void acceptRequirementInvitation(Long requirementId, Long artisanId) {
        CustomRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        // 验证当前匠人是否是被邀请的匠人
        if (requirement.getInvitedArtisanId() == null || !requirement.getInvitedArtisanId().equals(artisanId)) {
            throw new RuntimeException("No invitation found for this artisan");
        }

        // 验证状态是否为邀请状态
        if (!CustomRequirement.STATUS_ARTISAN_INVITED.equals(requirement.getStatus())) {
            throw new RuntimeException("Requirement is not in invitation status");
        }

        // 更新状态为沟通中，并设置分配的匠人
        requirement.setStatus(CustomRequirement.STATUS_COMMUNICATING);
        requirement.setAssignedArtisanId(artisanId);
        requirement.setInvitedArtisanId(null); // 清除邀请状态
        requirementRepository.save(requirement);

        // 发送系统消息通知双方
        chatService.sendTextMessage(
                requirementId,
                artisanId,
                requirement.getUserId(),
                "[系统] 匠人已接受您的定制需求邀请，现在可以开始详细沟通了。");
    }

    /**
     * 匠人拒绝定制需求邀请
     */
    @Transactional
    public void rejectRequirementInvitation(Long requirementId, Long artisanId) {
        CustomRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new RuntimeException("Requirement not found"));

        if (artisanId.equals(requirement.getAssignedArtisanId())) {
            requirement.setAssignedArtisanId(null);
            requirement.setInvitedArtisanId(null);

            try {
                ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement.getDescription());
                if (result.getMatches() != null && !result.getMatches().isEmpty()) {
                    List<Long> candidateIds = result.getMatches().stream()
                            .map(ArtisanMatchService.ArtisanMatchDTO::getArtisanId)
                            .filter(id -> !id.equals(artisanId))
                            .toList();

                    if (!candidateIds.isEmpty()) {
                        Long nextArtisanId = candidateIds.stream()
                                .min(Comparator.comparingLong(id -> requirementRepository.countByAssignedArtisanId(id)))
                                .orElse(candidateIds.get(0));

                        requirement.setAssignedArtisanId(nextArtisanId);
                        requirement.setStatus(CustomRequirement.STATUS_COMMUNICATING);
                        requirementRepository.save(requirement);

                        chatService.sendTextMessage(
                                requirementId,
                                nextArtisanId,
                                requirement.getUserId(),
                                "[系统] 平台已重新推荐并分配该定制需求，可以开始沟通细节。");
                        chatService.sendTextMessage(
                                requirementId,
                                artisanId,
                                requirement.getUserId(),
                                "[系统] 该匠人已拒绝承接，平台已为需求重新分配其他匠人。");
                        return;
                    }
                }
            } catch (Exception ignored) {
            }

            requirement.setStatus(CustomRequirement.STATUS_INIT);
            requirementRepository.save(requirement);
            chatService.sendTextMessage(
                    requirementId,
                    artisanId,
                    requirement.getUserId(),
                    "[系统] 当前匠人暂时无法承接该需求，平台暂未找到新的可分配匠人，请稍后再试。");
            return;
        }

        // 验证当前匠人是否是被邀请的匠人
        if (requirement.getInvitedArtisanId() == null || !requirement.getInvitedArtisanId().equals(artisanId)) {
            throw new RuntimeException("No invitation found for this artisan");
        }

        // 验证状态是否为邀请状态
        if (!CustomRequirement.STATUS_ARTISAN_INVITED.equals(requirement.getStatus())) {
            throw new RuntimeException("Requirement is not in invitation status");
        }

        // 寻找下一位匠人
        try {
            ArtisanMatchService.MatchResult result = artisanMatchService.matchArtisans(requirement.getDescription());
            if (result.getMatches() != null && !result.getMatches().isEmpty()) {
                List<Long> candidateIds = result.getMatches().stream()
                        .map(ArtisanMatchService.ArtisanMatchDTO::getArtisanId)
                        .filter(id -> !id.equals(artisanId)) // 排除已拒绝的匠人
                        .toList();

                if (!candidateIds.isEmpty()) {
                    Long nextArtisanId = candidateIds.stream()
                            .min(Comparator.comparingLong(id -> requirementRepository.countByAssignedArtisanId(id)))
                            .orElse(candidateIds.get(0));

                    requirement.setInvitedArtisanId(nextArtisanId);
                    requirementRepository.save(requirement);

                    // 发送邀请给下一位匠人
                    chatService.sendRequirementInvitation(
                            requirementId,
                            nextArtisanId,
                            requirement.getUserId(),
                            requirement.getTitle(),
                            requirement.getDescription());

                    // 通知原匠人已拒绝
                    chatService.sendTextMessage(
                            requirementId,
                            artisanId,
                            requirement.getUserId(),
                            "[系统] 您已拒绝该定制需求，系统正在为您寻找其他合适的匠人。");
                    return;
                }
            }
        } catch (Exception ignored) {
        }

        // 如果没有找到其他合适的匠人，重置状态为初始状态
        requirement.setStatus(CustomRequirement.STATUS_INIT);
        requirement.setInvitedArtisanId(null);
        requirementRepository.save(requirement);

        // 通知用户当前匠人已拒绝，正在寻找其他匠人
        chatService.sendTextMessage(
                requirementId,
                artisanId,
                requirement.getUserId(),
                "[系统] 当前匠人暂时无法承接您的需求，系统正在为您寻找其他合适的匠人，请耐心等待。");
    }

    private String mapStatus(String status) {
        return switch (status) {
            case CustomRequirement.STATUS_INIT -> "init";
            case CustomRequirement.STATUS_ARTISAN_INVITED -> "artisan_invited";
            case CustomRequirement.STATUS_COMMUNICATING -> "communicating";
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
        private VisitorInfo visitorInfo;
        private String assignedArtisanId;
        private String assignedArtisanName;
        private String assignedArtisanAvatar;
        private Long createdAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class SubmissionResultDTO {
        private String id;
        private CustomRequestDTO request;
        private AssignedArtisanDTO assignedArtisan;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class AssignedArtisanDTO {
        private String id;
        private String name;
        private String avatar;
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
