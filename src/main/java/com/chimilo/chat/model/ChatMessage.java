package com.chimilo.chat.model;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "chat_messages")
public class ChatMessage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private UserAccount sender;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(length = 36)
    private String attachmentKey;

    @Column(length = 16)
    private String attachmentType;

    @Column(length = 100)
    private String attachmentMimeType;

    @Column(length = 255)
    private String attachmentName;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean forwarded;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatMessage() {
    }

    public ChatMessage(Conversation conversation, UserAccount sender, String content) {
        this.conversation = conversation;
        this.sender = sender;
        this.content = content;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Conversation getConversation() {
        return conversation;
    }

    public UserAccount getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public String getAttachmentKey() {
        return attachmentKey;
    }

    public String getAttachmentType() {
        return attachmentType;
    }

    public String getAttachmentMimeType() {
        return attachmentMimeType;
    }

    public String getAttachmentName() {
        return attachmentName;
    }

    public boolean isForwarded() {
        return forwarded;
    }

    public void setAttachment(String key, String type, String mimeType) {
        setAttachment(key, type, mimeType, null);
    }

    public void setAttachment(String key, String type, String mimeType, String name) {
        attachmentKey = key;
        attachmentType = type;
        attachmentMimeType = mimeType;
        attachmentName = name;
    }

    public void markForwarded() {
        forwarded = true;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
