package com.craftsman.repository;

import com.craftsman.entity.CommunityPost;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

    List<CommunityPost> findByIsDeletedOrderByCreatedAtDesc(Integer isDeleted);

    List<CommunityPost> findByArtisanIdAndIsDeletedOrderByCreatedAtDesc(Long artisanId, Integer isDeleted);

    List<CommunityPost> findByIsDeletedAndAuditStatusOrderByCreatedAtDesc(Integer isDeleted, String auditStatus);

    List<CommunityPost> findByArtisanIdAndIsDeletedAndAuditStatusOrderByCreatedAtDesc(
            Long artisanId,
            Integer isDeleted,
            String auditStatus);
}
