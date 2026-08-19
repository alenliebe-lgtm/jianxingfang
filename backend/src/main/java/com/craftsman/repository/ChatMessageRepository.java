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
     * 会话最近消息（倒序分页，用于首屏取最近 N 条）
     */
    @Query("SELECT c FROM ChatMessage c WHERE c.conversationId = :conversationId ORDER BY c.id DESC")
    List<ChatMessage> findByConversationIdOrderByIdDesc(@Param("conversationId") Long conversationId,
            org.springframework.data.domain.Pageable pageable);

    /**
     * 增量拉取：会话内 id 大于 afterId 的消息（正序）
     */
    List<ChatMessage> findByConversationIdAndIdGreaterThanOrderByIdAsc(Long conversationId, Long afterId);

    /**
     * 把某会话下对方发送的未读消息标记为已读
     */
    @Modifying
    @Query("UPDATE ChatMessage c SET c.isRead = true WHERE c.conversationId = :conversationId AND c.senderId != :currentUserId AND c.isRead = false")
    void markConversationRead(@Param("conversationId") Long conversationId, @Param("currentUserId") Long currentUserId);

    /**
     * 某会话内对方发来的未读数
     */
    @Query("SELECT COUNT(c) FROM ChatMessage c WHERE c.conversationId = :conversationId AND c.senderId != :currentUserId AND c.isRead = false")
    Long countUnreadInConversation(@Param("conversationId") Long conversationId, @Param("currentUserId") Long currentUserId);

    /**
     * 我参与的所有会话的未读总数（对方发来且未读）
     */
    @Query("SELECT COUNT(c) FROM ChatMessage c WHERE c.conversationId IN :conversationIds AND c.senderId != :currentUserId AND c.isRead = false")
    Long countUnreadTotal(@Param("conversationIds") List<Long> conversationIds, @Param("currentUserId") Long currentUserId);
}
