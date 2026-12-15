package com.chimilo.chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ConversationSummary;
import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.dto.MessageReceiptCounts;
import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.ChatMessageReceipt;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ChatMessageReceiptRepository;
import com.chimilo.chat.repository.ConversationMemberRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.MediaStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.server.ResponseStatusException;

class ConversationServiceTest {
    private ConversationRepository conversations;
    private ConversationMemberRepository memberships;
    private ChatMessageRepository messages;
    private ChatMessageReceiptRepository receipts;
    private PresenceRegistry presenceRegistry;
    private UserAccountRepository users;
    private SimpMessagingTemplate messagingTemplate;
    private ConversationService service;

    @BeforeEach
    void setUp() {
        conversations = org.mockito.Mockito.mock(ConversationRepository.class);
        memberships = org.mockito.Mockito.mock(ConversationMemberRepository.class);
        messages = org.mockito.Mockito.mock(ChatMessageRepository.class);
        receipts = org.mockito.Mockito.mock(ChatMessageReceiptRepository.class);
        presenceRegistry = org.mockito.Mockito.mock(PresenceRegistry.class);
        when(presenceRegistry.isUserOnline(any(UUID.class))).thenReturn(true);
        users = org.mockito.Mockito.mock(UserAccountRepository.class);
        messagingTemplate = org.mockito.Mockito.mock(SimpMessagingTemplate.class);
        service = new ConversationService(
                conversations, memberships, messages, receipts, users, messagingTemplate,
                org.mockito.Mockito.mock(MediaStorageService.class), presenceRegistry);
    }

    @Test
    void addingVerifiedUserStoresInviterAndSendsPrivateConversationUpdate() throws Exception {
        UserAccount inviter = user("inviter@example.test", "Asha", "Musa");
        UserAccount invited = user("invited@example.test", "Juma", "Kito");
        UUID conversationId = UUID.randomUUID();
        Conversation group = new Conversation(ConversationType.GROUP, "Study group");
        setField(group, "id", conversationId);
        group.addMember(inviter, inviter);
        group.getMemberships().iterator().next().setGroupAdmin(true);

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

    @Test
    void regularMembersCannotAddPeopleToGroup() throws Exception {
        UserAccount owner = user("owner@example.test", "Asha", "Musa");
        UserAccount member = user("member@example.test", "Nia", "Musa");
        UUID conversationId = UUID.randomUUID();
        Conversation group = new Conversation(ConversationType.GROUP, "Private group");
        setField(group, "id", conversationId);
        group.addMember(owner, owner);
        group.addMember(member, member);
        group.getMemberships().stream()
                .filter(membership -> membership.getUser().getId().equals(owner.getId()))
                .findFirst()
                .orElseThrow()
                .setGroupAdmin(true);
        when(users.findByEmailIgnoreCase(member.getEmail())).thenReturn(Optional.of(member));
        when(conversations.findById(conversationId)).thenReturn(Optional.of(group));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> service.addGroupMembers(member, conversationId, List.of(UUID.randomUUID())));

        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void leavingAsLastAdminPromotesAnExistingMember() throws Exception {
        UserAccount admin = user("admin@example.test", "Asha", "Musa");
        UserAccount member = user("member@example.test", "Juma", "Kito");
        UUID conversationId = UUID.randomUUID();
        Conversation group = new Conversation(ConversationType.GROUP, "Study group");
        setField(group, "id", conversationId);
        group.addMember(admin, admin);
        group.addMember(member, admin);
        group.getMemberships().stream()
                .filter(membership -> membership.getUser().getId().equals(admin.getId()))
                .findFirst()
                .orElseThrow()
                .setGroupAdmin(true);
        when(users.findByEmailIgnoreCase(admin.getEmail())).thenReturn(Optional.of(admin));
        when(conversations.findById(conversationId)).thenReturn(Optional.of(group));
        when(conversations.save(group)).thenReturn(group);
        when(messages.findFirstByConversation_IdOrderByCreatedAtDesc(conversationId))
                .thenReturn(Optional.empty());

        ConversationSummary summary = service.leaveGroup(admin, conversationId);

        assertEquals(1, summary.members().size());
        assertEquals(member.getId(), summary.members().get(0).id());
        assertTrue(summary.members().get(0).admin());
        verify(memberships).deleteById(
                new com.chimilo.chat.model.ConversationMemberId(conversationId, admin.getId()));
    }

    @Test
    void readingMessageNotifiesSenderWithUpdatedReceiptCounts() throws Exception {
        UserAccount sender = user("sender@example.test", "Asha", "Musa");
        UserAccount reader = user("reader@example.test", "Juma", "Kito");
        UUID conversationId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();
        Conversation conversation = new Conversation(ConversationType.DIRECT, null);
        setField(conversation, "id", conversationId);
        conversation.addMember(sender);
        conversation.addMember(reader);
        ChatMessage message = new ChatMessage(conversation, sender, "Hello");
        setField(message, "id", messageId);
        ChatMessageReceipt receipt = new ChatMessageReceipt(message, reader);
        MessageReceiptCounts counts = new MessageReceiptCounts(messageId, 1, 1, 1);
        when(users.findByEmailIgnoreCase(reader.getEmail())).thenReturn(Optional.of(reader));
        when(conversations.findById(conversationId)).thenReturn(Optional.of(conversation));
        when(messages.findAllById(Set.of(messageId))).thenReturn(List.of(message));
        when(receipts.findByMessage_IdInAndUser_Id(List.of(messageId), reader.getId()))
                .thenReturn(List.of(receipt));
        when(receipts.findReceiptCounts(List.of(messageId))).thenReturn(List.of(counts));

        service.markMessageReceipts(reader, conversationId, List.of(messageId), true);

        assertTrue(receipt.getReadAt() != null);
        verify(messagingTemplate).convertAndSendToUser(
                eq(sender.getEmail()), eq("/queue/receipt-updates"), eq(counts));
    }

    @Test
    void forwardsTextMessageToSelectedConversation() throws Exception {
        UserAccount sender = user("sender@example.test", "Asha", "Musa");
        UserAccount sourcePeer = user("source@example.test", "Nia", "Musa");
        UserAccount targetPeer = user("target@example.test", "Juma", "Kito");
        UUID sourceConversationId = UUID.randomUUID();
        UUID targetConversationId = UUID.randomUUID();
        UUID sourceMessageId = UUID.randomUUID();
        Conversation sourceConversation = new Conversation(ConversationType.DIRECT, null);
        Conversation targetConversation = new Conversation(ConversationType.DIRECT, null);
        setField(sourceConversation, "id", sourceConversationId);
        setField(targetConversation, "id", targetConversationId);
        sourceConversation.addMember(sender);
        sourceConversation.addMember(sourcePeer);
        targetConversation.addMember(sender);
        targetConversation.addMember(targetPeer);
        ChatMessage sourceMessage = new ChatMessage(sourceConversation, sourcePeer, "Hello");
        setField(sourceMessage, "id", sourceMessageId);
        when(users.findByEmailIgnoreCase(sender.getEmail())).thenReturn(Optional.of(sender));
        when(messages.findById(sourceMessageId)).thenReturn(Optional.of(sourceMessage));
        when(conversations.findById(sourceConversationId)).thenReturn(Optional.of(sourceConversation));
        when(conversations.findById(targetConversationId)).thenReturn(Optional.of(targetConversation));
        when(conversations.save(targetConversation)).thenReturn(targetConversation);
        when(messages.saveAndFlush(any(ChatMessage.class))).thenAnswer(invocation -> {
            ChatMessage forwarded = invocation.getArgument(0);
            setField(forwarded, "id", UUID.randomUUID());
            return forwarded;
        });
        when(receipts.findReceiptCounts(anyList())).thenReturn(List.of());

        List<ChatMessageDto> forwarded = service.forwardMessage(
                sender, sourceMessageId, List.of(targetConversationId));

        assertEquals(1, forwarded.size());
        assertTrue(forwarded.get(0).forwarded());
        assertEquals("Hello", forwarded.get(0).content());
        verify(messagingTemplate).convertAndSendToUser(
                eq(targetPeer.getEmail()),
                eq("/queue/conversations/" + targetConversationId),
                any(ChatMessageDto.class));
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
