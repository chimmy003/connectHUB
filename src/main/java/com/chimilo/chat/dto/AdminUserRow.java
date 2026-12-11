package com.chimilo.chat.dto;

import java.time.Instant;
import java.util.UUID;

import com.chimilo.chat.model.Role;

public record AdminUserRow(
        UUID id,
        String firstName,
        String lastName,
        String email,
        Role role,
        Instant createdAt,
        long messagesSent,
        boolean currentUser) {
}
