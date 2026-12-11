package com.chimilo.chat.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {
    Optional<Conversation> findFirstByType(ConversationType type);

    @Query("""
            select distinct c from Conversation c
            join c.memberships membership
            where membership.user.id = :userId
            order by c.updatedAt desc
            """)
    List<Conversation> findConversationsForMember(@Param("userId") UUID userId);

    @Query("""
            select c from Conversation c
            join c.memberships firstMembership
            join c.memberships secondMembership
            where c.type = :type
              and firstMembership.user.id = :firstId
              and secondMembership.user.id = :secondId
              and size(c.memberships) = 2
            """)
    Optional<Conversation> findDirectBetweenUsers(
            @Param("type") ConversationType type,
            @Param("firstId") UUID firstId,
            @Param("secondId") UUID secondId);
}
