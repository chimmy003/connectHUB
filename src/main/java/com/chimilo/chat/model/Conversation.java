package com.chimilo.chat.model;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "conversations")
public class Conversation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConversationType type;

    @Column(length = 80)
    private String name;

    @OneToMany(mappedBy = "conversation", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    private Set<ConversationMember> memberships = new HashSet<>();

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Conversation() {
    }

    public Conversation(ConversationType type, String name) {
        this.type = type;
        this.name = name;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public ConversationType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public Set<UserAccount> getMembers() {
        return memberships.stream().map(ConversationMember::getUser)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public Set<ConversationMember> getMemberships() {
        return memberships;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void addMember(UserAccount user) {
        addMember(user, null);
    }

    public void addMember(UserAccount user, UserAccount addedBy) {
        boolean alreadyMember = memberships.stream()
                .anyMatch(membership -> membership.getUser().getId().equals(user.getId()));
        if (!alreadyMember) {
            memberships.add(new ConversationMember(this, user, addedBy));
        }
    }

    public void removeMember(UUID userId) {
        memberships.removeIf(membership -> membership.getUser().getId().equals(userId));
    }

    public void touch() {
        updatedAt = Instant.now();
    }
}
