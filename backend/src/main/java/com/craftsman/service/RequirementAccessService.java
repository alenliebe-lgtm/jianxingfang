package com.craftsman.service;

import com.craftsman.entity.CustomRequirement;
import com.craftsman.entity.User;
import com.craftsman.repository.CustomRequirementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RequirementAccessService {

    private final CustomRequirementRepository requirementRepository;

    public CustomRequirement requireAccessibleRequirement(Long requirementId, User user) {
        CustomRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new RuntimeException("需求不存在"));

        if (user.isAdmin()) {
            return requirement;
        }

        if (requirement.getUserId().equals(user.getId())) {
            return requirement;
        }

        if (user.isArtisan()) {
            if (requirement.getAssignedArtisanId() == null
                    || !requirement.getAssignedArtisanId().equals(user.getId())) {
                throw new RuntimeException("无权访问该需求");
            }
            return requirement;
        }

        if (user.isConsumer()) {
            if (!requirement.getUserId().equals(user.getId())) {
                throw new RuntimeException("无权访问该需求");
            }
            return requirement;
        }

        throw new RuntimeException("无权访问该需求");
    }
}
