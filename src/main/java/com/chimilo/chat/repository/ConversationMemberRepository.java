package com.chimilo.chat.repository;

import java.util.List;
import java.util.UUID;

import com.chimilo.chat.model.ConversationMember;
import com.chimilo.chat.model.ConversationMemberId;
import com.chimilo.chat.model.ConversationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, ConversationMemberId> {
    @Query("""
            select membership.conversation.id from ConversationMember membership
            where membership.user.id = :userId and membership.conversation.type = :type
            """)
    List<UUID> findConversationIds(
            @Param("userId") UUID userId,
            @Param("type") ConversationType type);

    @Modifying
    @Query("update ConversationMember membership set membership.addedBy = null where membership.addedBy.id = :userId")
    int clearAddedBy(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from ConversationMember membership where membership.user.id = :userId")
    int deleteForUser(@Param("userId") UUID userId);

    @Modifying
    @Query("delete from ConversationMember membership where membership.conversation.id in :conversationIds")
    int deleteForConversations(@Param("conversationIds") List<UUID> conversationIds);
}
