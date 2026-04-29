package com.craftsman.service;

import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.CustomRequirementRepository;
import com.craftsman.repository.DesignProposalRepository;
import com.craftsman.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomServiceAssignmentTest {

    @Mock
    private CustomRequirementRepository requirementRepository;

    @Mock
    private DesignProposalRepository proposalRepository;

    @Mock
    private CustomOrderService customOrderService;

    @Mock
    private ChatService chatService;

    @Mock
    private ArtisanMatchService artisanMatchService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private CustomService customService;

    @Test
    void submitRequest_WhenNoPreferredArtisan_AssignsRecommendedArtisan() {
        ArtisanMatchService.ArtisanMatchDTO match = ArtisanMatchService.ArtisanMatchDTO.builder()
                .artisanId(2L)
                .artisanName("artisan2")
                .matchScore(92)
                .build();
        when(artisanMatchService.matchArtisans("custom ceramic vase"))
                .thenReturn(ArtisanMatchService.MatchResult.builder()
                        .matches(List.of(match))
                        .summary("matched")
                        .build());
        when(requirementRepository.save(any(CustomRequirement.class))).thenAnswer(invocation -> {
            CustomRequirement requirement = invocation.getArgument(0);
            requirement.setId(11L);
            return requirement;
        });

        CustomRequirement saved = customService.submitRequest(1L, Map.of(
                "description", "custom ceramic vase",
                "budgetMin", 100,
                "budgetMax", 300,
                "deadline", "2026-05-20"));

        assertEquals(2L, saved.getAssignedArtisanId());
        assertEquals(CustomRequirement.STATUS_COMMUNICATING, saved.getStatus());

        ArgumentCaptor<CustomRequirement> captor = ArgumentCaptor.forClass(CustomRequirement.class);
        verify(requirementRepository).save(captor.capture());
        assertEquals(2L, captor.getValue().getAssignedArtisanId());
        verify(chatService).sendTextMessage(eq(11L), eq(2L), eq(1L), any(String.class));
    }

    @Test
    void buildSubmissionResult_IncludesAssignedArtisanProfile() {
        CustomRequirement requirement = CustomRequirement.builder()
                .id(11L)
                .userId(1L)
                .description("custom ceramic vase")
                .assignedArtisanId(2L)
                .status(CustomRequirement.STATUS_COMMUNICATING)
                .build();
        User artisan = User.builder()
                .id(2L)
                .username("artisan2")
                .nickname("Ceramic Studio")
                .role(User.ROLE_ARTISAN)
                .avatar("/uploads/avatar.png")
                .build();
        when(userRepository.findById(2L)).thenReturn(Optional.of(artisan));

        CustomService.SubmissionResultDTO result = customService.buildSubmissionResult(requirement);

        assertEquals("11", result.getId());
        assertNotNull(result.getAssignedArtisan());
        assertEquals("2", result.getAssignedArtisan().getId());
        assertEquals("Ceramic Studio", result.getAssignedArtisan().getName());
        assertEquals("2", result.getRequest().getAssignedArtisanId());
    }

    @Test
    void rejectRequirementInvitation_WhenAssignedArtisanRejects_ReassignsNextMatch() {
        CustomRequirement requirement = CustomRequirement.builder()
                .id(11L)
                .userId(1L)
                .description("custom ceramic vase")
                .assignedArtisanId(2L)
                .status(CustomRequirement.STATUS_COMMUNICATING)
                .build();
        ArtisanMatchService.ArtisanMatchDTO rejected = ArtisanMatchService.ArtisanMatchDTO.builder()
                .artisanId(2L)
                .artisanName("artisan2")
                .matchScore(95)
                .build();
        ArtisanMatchService.ArtisanMatchDTO next = ArtisanMatchService.ArtisanMatchDTO.builder()
                .artisanId(3L)
                .artisanName("artisan3")
                .matchScore(90)
                .build();

        when(requirementRepository.findById(11L)).thenReturn(Optional.of(requirement));
        when(artisanMatchService.matchArtisans("custom ceramic vase"))
                .thenReturn(ArtisanMatchService.MatchResult.builder()
                        .matches(List.of(rejected, next))
                        .summary("matched")
                        .build());
        when(requirementRepository.save(any(CustomRequirement.class))).thenAnswer(invocation -> invocation.getArgument(0));

        customService.rejectRequirementInvitation(11L, 2L);

        assertEquals(3L, requirement.getAssignedArtisanId());
        assertEquals(CustomRequirement.STATUS_COMMUNICATING, requirement.getStatus());
        verify(chatService).sendTextMessage(eq(11L), eq(3L), eq(1L), any(String.class));
    }
}
