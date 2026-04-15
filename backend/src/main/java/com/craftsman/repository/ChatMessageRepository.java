package com.craftsman.repository;

import com.craftsman.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 聊天消息数据访问层
 */
@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /**
     * 按定制需求ID查询消息，按时间正序排列 (兼容旧有，仅用于没传artisanId的情况)
     */
    List<ChatMessage> findByRequirementIdOrderByCreatedAtAsc(Long requirementId);

    /**
     * 按定制需求ID和匠人ID查询消息，按时间正序排列
     */
    List<ChatMessage> findByRequirementIdAndArtisanIdOrderByCreatedAtAsc(Long requirementId, Long artisanId);

    List<ChatMessage> findByRequirementIdInAndArtisanIdIsNotNullOrderByCreatedAtDesc(List<Long> requirementIds);

    List<ChatMessage> findByRequirementIdInAndArtisanIdOrderByCreatedAtDesc(List<Long> requirementIds, Long artisanId);

    /**
     * 查询某个需求中所有参与聊天的匠人ID
     */
    @Query("SELECT DISTINCT c.artisanId FROM ChatMessage c WHERE c.requirementId = :requirementId AND c.artisanId IS NOT NULL")
    List<Long> findDistinctArtisanIdByRequirementId(@Param("requirementId") Long requirementId);

    /**
     * 将某个定制需求由于特定匠人下，对方发送的未读消息标记为已读
     */
    @Modifying
    @Query("UPDATE ChatMessage c SET c.isRead = true WHERE c.requirementId = :requirementId AND c.artisanId = :artisanId AND c.senderId != :currentUserId AND c.isRead = false")
    void markMessagesAsRead(@Param("requirementId") Long requirementId, @Param("artisanId") Long artisanId,
            @Param("currentUserId") Long currentUserId);
}
