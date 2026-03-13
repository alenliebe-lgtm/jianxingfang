package com.craftsman.repository;

import com.craftsman.entity.DesignProposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 设计方案数据访问层
 */
@Repository
public interface DesignProposalRepository extends JpaRepository<DesignProposal, Long> {

    /**
     * 按定制需求ID查询方案列表
     */
    List<DesignProposal> findByRequirementIdOrderByCreatedAtDesc(Long requirementId);

    /**
     * 按定制需求ID和匠人ID查询方案列表
     */
    List<DesignProposal> findByRequirementIdAndArtisanIdOrderByCreatedAtDesc(Long requirementId, Long artisanId);
}
