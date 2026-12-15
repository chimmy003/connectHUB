package com.chimilo.chat.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "chat_message_receipts")
@IdClass(ChatMessageReceiptId.class)
public class ChatMessageReceipt {
    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ChatMessage message;

    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private UserAccount user;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected ChatMessageReceipt() {
    }

    public ChatMessageReceipt(ChatMessage message, UserAccount user) {
        this.message = message;
        this.user = user;
    }

    public ChatMessage getMessage() {
        return message;
    }

    public UserAccount getUser() {
        return user;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    public void markDelivered(Instant timestamp) {
        if (deliveredAt == null) {
            deliveredAt = timestamp;
        }
    }

    public void markRead(Instant timestamp) {
        markDelivered(timestamp);
        if (readAt == null) {
            readAt = timestamp;
        }
    }
}
