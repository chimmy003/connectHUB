package com.chimilo.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ConversationSummary;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.MediaStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.server.ResponseStatusException;

class ConversationServiceTest {
    private ConversationRepository conversations;
    private ChatMessageRepository messages;
    private UserAccountRepository users;
    private SimpMessagingTemplate messagingTemplate;
    private ConversationService service;

    @BeforeEach
    void setUp() {
        conversations = org.mockito.Mockito.mock(ConversationRepository.class);
        messages = org.mockito.Mockito.mock(ChatMessageRepository.class);
        users = org.mockito.Mockito.mock(UserAccountRepository.class);
        messagingTemplate = org.mockito.Mockito.mock(SimpMessagingTemplate.class);
        service = new ConversationService(
                conversations, messages, users, messagingTemplate,
                org.mockito.Mockito.mock(MediaStorageService.class));
    }

    @Test
    void addingVerifiedUserStoresInviterAndSendsPrivateConversationUpdate() throws Exception {
        UserAccount inviter = user("inviter@example.test", "Asha", "Musa");
        UserAccount invited = user("invited@example.test", "Juma", "Kito");
        UUID conversationId = UUID.randomUUID();
        Conversation group = new Conversation(ConversationType.GROUP, "Study group");
        setField(group, "id", conversationId);
        group.addMember(inviter, inviter);

        when(users.findByEmailIgnoreCase(inviter.getEmail())).thenReturn(Optional.of(inviter));
        when(conversations.findById(conversationId)).thenReturn(Optional.of(group));
        when(users.findAllById(Set.of(invited.getId()))).thenReturn(List.of(invited));
        when(conversations.save(group)).thenReturn(group);
        when(messages.findFirstByConversation_IdOrderByCreatedAtDesc(conversationId))
                .thenReturn(Optional.empty());

        ConversationSummary summary = service.addGroupMembers(inviter, conversationId, List.of(invited.getId()));

        assertEquals(2, summary.members().size());
        assertTrue(summary.members().stream().anyMatch(member ->
                member.id().equals(invited.getId()) && member.addedByName().equals(inviter.getDisplayName())));
        verify(messagingTemplate).convertAndSendToUser(
                eq(invited.getEmail()), eq("/queue/conversation-updates"), eq(summary));
    }

    @Test
    void addingMembersRequiresExistingGroupMembership() throws Exception {
        UserAccount outsider = user("outsider@example.test", "Nia", "Musa");
        UUID conversationId = UUID.randomUUID();
        Conversation group = new Conversation(ConversationType.GROUP, "Private group");
        setField(group, "id", conversationId);

        when(users.findByEmailIgnoreCase(outsider.getEmail())).thenReturn(Optional.of(outsider));
        when(conversations.findById(conversationId)).thenReturn(Optional.of(group));

        assertThrows(ResponseStatusException.class,
                () -> service.addGroupMembers(outsider, conversationId, List.of(UUID.randomUUID())));
        verifyNoInteractions(messagingTemplate);
    }

    private UserAccount user(String email, String firstName, String lastName) throws Exception {
        UserAccount user = new UserAccount(firstName, lastName, email, "encoded-password");
        setField(user, "id", UUID.randomUUID());
        setField(user, "emailVerified", true);
        return user;
    }

    private void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
