package com.chimilo.chat.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.chimilo.chat.dto.OnlineUser;
import org.springframework.stereotype.Component;

@Component
public class PresenceRegistry {
    private final Map<String, UUID> sessionUsers = new HashMap<>();
    private final Map<UUID, UserPresence> onlineUsers = new HashMap<>();

    public synchronized PresenceChange join(String sessionId, UUID userId, String displayName) {
        UUID existingUser = sessionUsers.get(sessionId);
        if (existingUser != null) {
            return new PresenceChange(false, onlineUsers.size(), onlineUsers.get(existingUser).displayName());
        }

        sessionUsers.put(sessionId, userId);
        UserPresence presence = onlineUsers.get(userId);
        if (presence == null) {
            onlineUsers.put(userId, new UserPresence(displayName, 1));
            return new PresenceChange(true, onlineUsers.size(), displayName);
        }

        onlineUsers.put(userId, new UserPresence(presence.displayName(), presence.sessions() + 1));
        return new PresenceChange(false, onlineUsers.size(), presence.displayName());
    }

    public synchronized PresenceChange leave(String sessionId) {
        UUID userId = sessionUsers.remove(sessionId);
        if (userId == null) {
            return null;
        }

        UserPresence presence = onlineUsers.get(userId);
        if (presence.sessions() <= 1) {
            onlineUsers.remove(userId);
            return new PresenceChange(true, onlineUsers.size(), presence.displayName());
        }

        onlineUsers.put(userId, new UserPresence(presence.displayName(), presence.sessions() - 1));
        return new PresenceChange(false, onlineUsers.size(), presence.displayName());
    }

    public synchronized boolean isOnline(String sessionId) {
        return sessionUsers.containsKey(sessionId);
    }

    public synchronized boolean isUserOnline(UUID userId) {
        return onlineUsers.containsKey(userId);
    }

    public synchronized List<OnlineUser> onlineUsers() {
        return onlineUsers.entrySet().stream()
                .map(entry -> new OnlineUser(entry.getKey(), entry.getValue().displayName()))
                .sorted(Comparator.comparing(OnlineUser::displayName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public synchronized void updateDisplayName(UUID userId, String displayName) {
        UserPresence presence = onlineUsers.get(userId);
        if (presence != null) {
            onlineUsers.put(userId, new UserPresence(displayName, presence.sessions()));
        }
    }

    public record PresenceChange(boolean announce, int onlineCount, String displayName) {
    }

    private record UserPresence(String displayName, int sessions) {
    }
}
