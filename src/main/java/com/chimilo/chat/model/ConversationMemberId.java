package com.chimilo.chat.model;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class ConversationMemberId implements Serializable {
    private UUID conversation;
    private UUID user;

    public ConversationMemberId() {
    }

    public ConversationMemberId(UUID conversation, UUID user) {
        this.conversation = conversation;
        this.user = user;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ConversationMemberId that)) {
            return false;
        }
        return Objects.equals(conversation, that.conversation)
                && Objects.equals(user, that.user);
    }

    @Override
    public int hashCode() {
        return Objects.hash(conversation, user);
    }
}
