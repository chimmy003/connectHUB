package com.chimilo.chat.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.security.Principal;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ChatMessageRequest;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.ConversationService;
import com.chimilo.chat.service.PresenceRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

class ChatControllerTest {
    @Test
    void authenticatedMemberCanSendBeforePresenceJoinIsProcessed() {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        PresenceRegistry presenceRegistry = mock(PresenceRegistry.class);
        ConversationService conversations = mock(ConversationService.class);
        UserAccountRepository users = mock(UserAccountRepository.class);
        ChatController controller = new ChatController(
                messagingTemplate, presenceRegistry, conversations, users);
        UUID conversationId = UUID.randomUUID();
        Principal principal = () -> "member@example.test";

        controller.send(new ChatMessageRequest(conversationId, "Hello"), principal);

        verify(conversations).sendMessage("member@example.test", conversationId, "Hello");
        verifyNoInteractions(presenceRegistry);
    }
}
