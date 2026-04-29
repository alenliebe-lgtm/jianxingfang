package com.craftsman.controller;

import com.craftsman.dto.ApiResponse;
import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.UserRepository;
import com.craftsman.service.CustomService;
import com.craftsman.service.RequirementAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/custom")
@RequiredArgsConstructor
public class CustomController {

    private final CustomService customService;
    private final UserRepository userRepository;
    private final RequirementAccessService requirementAccessService;

    @GetMapping("/requests")
    public ApiResponse<List<CustomService.CustomRequestDTO>> getRequests(
            @AuthenticationPrincipal UserDetails userDetails) {
        User user = getCurrentUser(userDetails);
        String role = user.isArtisan() ? "artisan" : "consumer";
        return ApiResponse.success(customService.getRequests(user.getId(), role));
    }

    @PostMapping("/requests")
    public ApiResponse<Object> submitRequest(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> data) {
        try {
            Long userId = getCurrentUserId(userDetails);
            CustomRequirement req = customService.submitRequest(userId, data);
            return ApiResponse.success("Requirement submitted", customService.buildSubmissionResult(req));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/requests/visitor")
    public ApiResponse<Object> submitVisitorRequest(@RequestBody Map<String, Object> data) {
        try {
            CustomRequirement req = customService.submitRequest(0L, data);
            return ApiResponse.success("Requirement submitted", customService.buildSubmissionResult(req));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/requests/{id}/status")
    public ApiResponse<String> updateStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            customService.updateStatusByOperator(id, body.get("status"), user.getId(), user.getRoleName());
            return ApiResponse.success("Status updated");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/requests/{id}/proposals")
    public ApiResponse<CustomService.ProposalDTO> createProposal(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Object> data) {
        try {
            User user = getCurrentUser(userDetails);
            if (!user.isArtisan()) {
                return ApiResponse.error("无权访问该需求");
            }
            requirementAccessService.requireAccessibleRequirement(id, user);
            Long artisanId = user.getId();
            return ApiResponse.success(customService.createProposal(id, artisanId, data));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/requests/{id}/proposals")
    public ApiResponse<List<CustomService.ProposalDTO>> getProposals(
            @PathVariable Long id,
            @RequestParam(required = false) Long artisanId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            CustomRequirement requirement = requirementAccessService.requireAccessibleRequirement(id, user);

            Long targetArtisanId;
            if (user.isArtisan() && !requirement.getUserId().equals(user.getId())) {
                targetArtisanId = user.getId();
            } else if (user.isConsumer() || requirement.getUserId().equals(user.getId())) {
                targetArtisanId = requirement.getAssignedArtisanId();
                if (artisanId != null && targetArtisanId != null && !targetArtisanId.equals(artisanId)) {
                    return ApiResponse.error("无权访问该需求");
                }
            } else {
                targetArtisanId = artisanId;
            }

            if (targetArtisanId == null) {
                return ApiResponse.success(List.of());
            }
            return ApiResponse.success(customService.getProposals(id, targetArtisanId));
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/proposals/{proposalId}/accept")
    public ApiResponse<String> acceptProposal(
            @PathVariable Long proposalId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            customService.acceptProposal(proposalId, user.getId(), user.getRoleName());
            return ApiResponse.success("Proposal accepted");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/proposals/{proposalId}/reject")
    public ApiResponse<String> rejectProposal(
            @PathVariable Long proposalId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            customService.rejectProposal(proposalId, user.getId(), user.getRoleName());
            return ApiResponse.success("Proposal rejected");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/requests/{requirementId}/accept-invitation")
    public ApiResponse<String> acceptRequirementInvitation(
            @PathVariable Long requirementId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            if (!user.isArtisan()) {
                return ApiResponse.error("Only artisans can accept invitations");
            }
            customService.acceptRequirementInvitation(requirementId, user.getId());
            return ApiResponse.success("Invitation accepted");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/requests/{requirementId}/reject-invitation")
    public ApiResponse<String> rejectRequirementInvitation(
            @PathVariable Long requirementId,
            @AuthenticationPrincipal UserDetails userDetails) {
        try {
            User user = getCurrentUser(userDetails);
            if (!user.isArtisan()) {
                return ApiResponse.error("Only artisans can reject invitations");
            }
            customService.rejectRequirementInvitation(requirementId, user.getId());
            return ApiResponse.success("Invitation rejected");
        } catch (Exception e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    private User getCurrentUser(UserDetails userDetails) {
        return userRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    private Long getCurrentUserId(UserDetails userDetails) {
        return getCurrentUser(userDetails).getId();
    }
}
