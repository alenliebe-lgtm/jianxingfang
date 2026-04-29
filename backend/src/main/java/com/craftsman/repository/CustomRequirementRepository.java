package com.craftsman.repository;

import com.craftsman.entity.CustomRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 定制需求数据访问层
 */
@Repository
public interface CustomRequirementRepository extends JpaRepository<CustomRequirement, Long> {

    /**
     * 查询用户的定制需求
     */
    List<CustomRequirement> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * 查询所有定制需求(匠人端 - 旧接口保留)
     */
    List<CustomRequirement> findAllByOrderByCreatedAtDesc();

    /**
     * 查询指定匠人被分配的定制需求
     */
    List<CustomRequirement> findByAssignedArtisanIdOrderByCreatedAtDesc(Long assignedArtisanId);

    List<CustomRequirement> findByUserIdOrAssignedArtisanIdOrderByCreatedAtDesc(Long userId, Long assignedArtisanId);

    /**
     * 统计指定匠人当前被分配的需求数（用于负载均衡）
     */
    long countByAssignedArtisanId(Long assignedArtisanId);
}
