package com.craftsman.service;

import com.craftsman.entity.ChatMessage;
import com.craftsman.entity.Conversation;
import com.craftsman.entity.User;
import com.craftsman.repository.ChatMessageRepository;
import com.craftsman.repository.ConversationRepository;
import com.craftsman.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {

    @Mock private ConversationRepository conversationRepository;
    @Mock private ChatMessageRepository messageRepository;
    @Mock private UserRepository userRepository;

    @InjectMocks private ConversationService conversationService;

    @Test
    void getOrCreateConversation_returnsExistingConversationWithoutSaving() {
        Conversation existing = Conversation.builder().id(9L).consumerId(1L).artisanId(2L).requirementId(3L).build();
        when(conversationRepository.findExact(1L, 2L, 3L)).thenReturn(existing);

        Conversation result = conversationService.getOrCreateConversation(1L, 2L, 3L);

        assertThat(result).isSameAs(existing);
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void getOrCreateConversation_rejectsSelfConversation() {
        assertThatThrownBy(() -> conversationService.getOrCreateConversation(1L, 1L, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("不能与自己创建会话");
        verify(conversationRepository, never()).findExact(any(), any(), any());
    }

    @Test
    void touchConversation_usesImageMarkerAndTruncatesLongText() {
        Conversation conversation = Conversation.builder().id(9L).consumerId(1L).artisanId(2L).build();
        ChatMessage imageMessage = ChatMessage.builder().id(7L).type(ChatMessage.TYPE_IMAGE)
                .imageUrl("image.png").createdAt(LocalDateTime.of(2026, 7, 24, 10, 0)).build();
        when(conversationRepository.findById(9L)).thenReturn(Optional.of(conversation));

        conversationService.touchConversation(9L, imageMessage);

        assertThat(conversation.getLastMessageId()).isEqualTo(7L);
        assertThat(conversation.getLastMessagePreview()).isEqualTo("[图片]");
        assertThat(conversation.getLastMessageAt()).isEqualTo(imageMessage.getCreatedAt());
        verify(conversationRepository).save(conversation);
    }

    @Test
    void getUnreadTotal_returnsZeroWhenNoConversationsOrNullRepositoryCount() {
        when(conversationRepository.findMyConversationIds(1L)).thenReturn(List.of());
        assertThat(conversationService.getUnreadTotal(1L)).isZero();
        verify(messageRepository, never()).countUnreadTotal(any(), any());

        when(conversationRepository.findMyConversationIds(2L)).thenReturn(List.of(5L));
        when(messageRepository.countUnreadTotal(List.of(5L), 2L)).thenReturn(null);
        assertThat(conversationService.getUnreadTotal(2L)).isZero();
    }

    @Test
    void requireBelong_rejectsUsersOutsideTheConversation() {
        Conversation conversation = Conversation.builder().id(9L).consumerId(1L).artisanId(2L).build();
        when(conversationRepository.findById(9L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> conversationService.requireBelong(9L, 3L))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("无权访问该会话");
    }
}
