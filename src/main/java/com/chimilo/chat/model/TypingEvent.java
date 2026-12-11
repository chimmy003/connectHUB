package com.chimilo.chat.model;

import java.util.UUID;

public record TypingEvent(UUID conversationId, String sender, boolean typing) {
}
