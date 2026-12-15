package com.chimilo.chat.model;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class ChatMessageReceiptId implements Serializable {
    private UUID message;
    private UUID user;

    public ChatMessageReceiptId() {
    }

    public ChatMessageReceiptId(UUID message, UUID user) {
        this.message = message;
        this.user = user;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ChatMessageReceiptId that)) {
            return false;
        }
        return Objects.equals(message, that.message) && Objects.equals(user, that.user);
    }

    @Override
    public int hashCode() {
        return Objects.hash(message, user);
    }
}
