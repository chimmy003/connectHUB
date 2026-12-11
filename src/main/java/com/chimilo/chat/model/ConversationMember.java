package com.chimilo.chat.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversation_members")
@IdClass(ConversationMemberId.class)
public class ConversationMember {
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "added_by_user_id")
    private UserAccount addedBy;

    @Column(name = "joined_at")
    private Instant joinedAt;

    protected ConversationMember() {
    }

    ConversationMember(Conversation conversation, UserAccount user, UserAccount addedBy) {
        this.conversation = conversation;
        this.user = user;
        this.addedBy = addedBy;
    }

    @PrePersist
    void onCreate() {
        if (joinedAt == null) {
            joinedAt = Instant.now();
        }
    }

    public UserAccount getUser() {
        return user;
    }

    public UserAccount getAddedBy() {
        return addedBy;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }
}
