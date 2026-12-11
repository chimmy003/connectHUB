package com.chimilo.chat.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.ConversationType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {
    List<ChatMessage> findByConversation_IdOrderByCreatedAtDesc(UUID conversationId, Pageable pageable);

    Optional<ChatMessage> findFirstByConversation_IdOrderByCreatedAtDesc(UUID conversationId);

    Optional<ChatMessage> findByAttachmentKey(String attachmentKey);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant start, Instant end);

    long countByConversation_Type(ConversationType type);

    long deleteBySender_Id(UUID senderId);

    @Modifying
    @Query("delete from ChatMessage message where message.conversation.id in :conversationIds")
    int deleteByConversationIds(@Param("conversationIds") List<UUID> conversationIds);
}
