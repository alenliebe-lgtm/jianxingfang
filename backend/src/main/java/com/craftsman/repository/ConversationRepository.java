package com.craftsman.repository;

import com.craftsman.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 聊天会话数据访问层
 */
@Repository
public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /**
     * 买家的全部会话（按最后消息时间倒序）
     */
    List<Conversation> findByConsumerIdOrderByLastMessageAtDesc(Long consumerId);

    /**
     * 匠人的全部会话（按最后消息时间倒序）
     */
    List<Conversation> findByArtisanIdOrderByLastMessageAtDesc(Long artisanId);

    /**
     * 获取或创建会话：按 (买家, 匠人, 需求) 精确查找，需求可为 null
     */
    @Query("SELECT c FROM Conversation c WHERE c.consumerId = :consumerId AND c.artisanId = :artisanId "
            + "AND ((:requirementId IS NULL AND c.requirementId IS NULL) OR c.requirementId = :requirementId)")
    Conversation findExact(@Param("consumerId") Long consumerId,
            @Param("artisanId") Long artisanId,
            @Param("requirementId") Long requirementId);

    /**
     * 我参与的所有会话 ID（买家或匠人）
     */
    @Query("SELECT c.id FROM Conversation c WHERE c.consumerId = :userId OR c.artisanId = :userId")
    List<Long> findMyConversationIds(@Param("userId") Long userId);
}