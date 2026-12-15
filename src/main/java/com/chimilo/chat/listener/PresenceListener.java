package com.chimilo.chat.listener;

import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.UserCount;
import com.chimilo.chat.service.ConversationService;
import com.chimilo.chat.service.PresenceRegistry;
import com.chimilo.chat.service.PresenceRegistry.PresenceChange;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Component
public class PresenceListener {
    private final PresenceRegistry presenceRegistry;
    private final ConversationService conversations;
    private final SimpMessagingTemplate messagingTemplate;

    public PresenceListener(PresenceRegistry presenceRegistry,
                            ConversationService conversations,
                            SimpMessagingTemplate messagingTemplate) {
        this.presenceRegistry = presenceRegistry;
        this.conversations = conversations;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        PresenceChange change = presenceRegistry.leave(event.getSessionId());
        if (change == null) {
            return;
        }

        if (change.announce()) {
            Conversation room = conversations.getOrCreatePublicRoom();
            messagingTemplate.convertAndSend(
                    "/topic/public",
                    new ChatMessageDto(
                            "LEAVE", null, room.getId(), null, change.displayName(), "",
                            java.time.Instant.now(), null, null, null, null, false, 0, 0, 0));
        }
        messagingTemplate.convertAndSend("/topic/users", new UserCount(change.onlineCount()));
        messagingTemplate.convertAndSend("/topic/presence", presenceRegistry.onlineUsers());
    }
}
