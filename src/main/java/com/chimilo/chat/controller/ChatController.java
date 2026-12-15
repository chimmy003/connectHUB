package com.chimilo.chat.controller;

import java.security.Principal;

import com.chimilo.chat.model.ApiModels.ChatMessageRequest;
import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.ChatError;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.TypingEvent;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.model.UserCount;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.ConversationService;
import com.chimilo.chat.service.PresenceRegistry;
import com.chimilo.chat.service.PresenceRegistry.PresenceChange;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class ChatController {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChatController.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final PresenceRegistry presenceRegistry;
    private final ConversationService conversations;
    private final UserAccountRepository users;

    public ChatController(SimpMessagingTemplate messagingTemplate,
                         PresenceRegistry presenceRegistry,
                         ConversationService conversations,
                         UserAccountRepository users) {
        this.messagingTemplate = messagingTemplate;
        this.presenceRegistry = presenceRegistry;
        this.conversations = conversations;
        this.users = users;
    }

    @MessageMapping("/chat.join")
    public void join(Principal principal, SimpMessageHeaderAccessor headers) {
        String sessionId = requireSessionId(headers);
        UserAccount user = requireUser(principal);
        PresenceChange change = presenceRegistry.join(sessionId, user.getId(), user.getDisplayName());
        Conversation room = conversations.getOrCreatePublicRoom();

        if (change.announce()) {
            messagingTemplate.convertAndSend(
                    "/topic/public", ChatMessageDto.system("JOIN", room.getId(), user));
        }
        messagingTemplate.convertAndSend("/topic/users", new UserCount(change.onlineCount()));
        messagingTemplate.convertAndSend("/topic/presence", presenceRegistry.onlineUsers());
    }

    @MessageMapping("/chat.send")
    public void send(ChatMessageRequest request, Principal principal) {
        if (request == null || request.conversationId() == null) {
            throw new IllegalArgumentException("A conversation and message are required.");
        }
        conversations.sendMessage(requirePrincipal(principal).getName(),
                request.conversationId(), request.content());
    }

    @MessageMapping("/chat.typing")
    public void typing(TypingEvent event, Principal principal) {
        if (event == null || event.conversationId() == null) {
            throw new IllegalArgumentException("Typing status is missing.");
        }
        conversations.broadcastTyping(
                requirePrincipal(principal).getName(), event.conversationId(), event.typing());
    }

    @MessageExceptionHandler
    public void handleMessageError(Exception exception, Principal principal) {
        if (principal != null) {
            String message = exception instanceof ResponseStatusException status
                    ? status.getReason()
                    : exception instanceof IllegalArgumentException || exception instanceof IllegalStateException
                            ? exception.getMessage()
                            : "Your message could not be sent. Please try again.";
            if (message == null || message.isBlank()) {
                message = "Your message could not be sent. Please try again.";
            }
            if (exception instanceof ResponseStatusException
                    || exception instanceof IllegalArgumentException
                    || exception instanceof IllegalStateException) {
                LOGGER.warn("WebSocket message rejected: {}", message);
            } else {
                LOGGER.error("WebSocket message handler failed.", exception);
            }
            messagingTemplate.convertAndSendToUser(
                    principal.getName(), "/queue/errors", new ChatError(message));
        }
    }

    private Principal requirePrincipal(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalStateException("Your account is not available. Please sign in again.");
        }
        return principal;
    }

    private String requireSessionId(SimpMessageHeaderAccessor headers) {
        String sessionId = headers == null ? null : headers.getSessionId();
        if (sessionId == null) {
            throw new IllegalStateException("The chat session is not available.");
        }
        return sessionId;
    }

    private UserAccount requireUser(Principal principal) {
        if (principal == null || principal.getName() == null) {
            throw new IllegalStateException("Your account is not available. Please sign in again.");
        }
        return users.findByEmailIgnoreCase(principal.getName())
                .orElseThrow(() -> new IllegalStateException("Your account is not available."));
    }
}
