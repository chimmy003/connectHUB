package com.chimilo.chat.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.ApiModels.ContactSummary;
import com.chimilo.chat.dto.MessageReceiptCounts;
import com.chimilo.chat.model.ApiModels.MemberSummary;
import com.chimilo.chat.model.ApiModels.ConversationSummary;
import com.chimilo.chat.model.ConversationMember;
import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.ChatMessageReceipt;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.TypingEvent;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ChatMessageReceiptRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.model.ConversationMemberId;
import com.chimilo.chat.repository.ConversationMemberRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.dto.StoredMedia;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;

@Service
public class ConversationService {
    private static final int HISTORY_LIMIT = 50;

    private final ConversationRepository conversations;
    private final ConversationMemberRepository memberships;
    private final ChatMessageRepository messages;
    private final ChatMessageReceiptRepository receipts;
    private final UserAccountRepository users;
    private final SimpMessagingTemplate messagingTemplate;
    private final MediaStorageService mediaStorage;
    private final PresenceRegistry presenceRegistry;

    public ConversationService(ConversationRepository conversations,
                               ConversationMemberRepository memberships,
                               ChatMessageRepository messages,
                               ChatMessageReceiptRepository receipts,
                               UserAccountRepository users,
                               SimpMessagingTemplate messagingTemplate,
                               MediaStorageService mediaStorage,
                               PresenceRegistry presenceRegistry) {
        this.conversations = conversations;
        this.memberships = memberships;
        this.messages = messages;
        this.receipts = receipts;
        this.users = users;
        this.messagingTemplate = messagingTemplate;
        this.mediaStorage = mediaStorage;
        this.presenceRegistry = presenceRegistry;
    }

    @Transactional
    public List<ConversationSummary> getConversations(UserAccount currentUser) {
        UserAccount member = requireUser(currentUser.getEmail());
        Conversation publicRoom = getOrCreatePublicRoom();
        publicRoom.addMember(member);
        conversations.save(publicRoom);

        return conversations.findConversationsForMember(member.getId())
                .stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ContactSummary> getContacts(UserAccount currentUser) {
        return users.findAllByEmailVerifiedTrueAndIdNotOrderByFirstNameAscLastNameAsc(currentUser.getId())
                .stream()
                .map(this::toContact)
                .toList();
    }

    @Transactional
    public ConversationSummary createDirect(UserAccount currentUser, UUID targetId) {
        UserAccount member = requireUser(currentUser.getEmail());
        requireOnline(member);
        if (member.getId().equals(targetId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot start a conversation with yourself.");
        }

        UserAccount target = users.findById(targetId)
                .filter(UserAccount::isEmailVerified)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "That account was not found."));

        Conversation conversation = conversations.findDirectBetweenUsers(
                        ConversationType.DIRECT, member.getId(), target.getId())
                .orElseGet(() -> {
                    Conversation created = new Conversation(ConversationType.DIRECT, null);
                    created.addMember(member);
                    created.addMember(target);
                    return conversations.save(created);
                });
        return toSummary(conversation);
    }

    @Transactional
    public ConversationSummary createGroup(UserAccount currentUser, String name, List<UUID> requestedUserIds) {
        UserAccount member = requireUser(currentUser.getEmail());
        requireOnline(member);
        List<UUID> memberIds = requestedUserIds == null ? List.of() : requestedUserIds;
        if (name == null || name.isBlank() || name.trim().length() > 80) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Group name must be 1–80 characters.");
        }
        if (memberIds.size() > 49) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A group can have at most 50 members.");
        }

        Set<UUID> uniqueIds = new HashSet<>(memberIds);
        uniqueIds.add(member.getId());
        List<UserAccount> groupUsers = users.findAllById(uniqueIds);
        if (groupUsers.size() != uniqueIds.size()
                || groupUsers.stream().anyMatch(user -> !user.isEmailVerified())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more selected accounts are unavailable.");
        }

        Conversation conversation = new Conversation(ConversationType.GROUP, name.trim());
        groupUsers.forEach(user -> conversation.addMember(user, member));
        conversation.getMemberships().stream()
                .filter(membership -> membership.getUser().getId().equals(member.getId()))
                .findFirst()
                .orElseThrow()
                .setGroupAdmin(true);
        return toSummary(conversations.save(conversation));
    }

    @Transactional
    public ConversationSummary addGroupMembers(
            UserAccount currentUser, UUID conversationId, List<UUID> requestedUserIds) {
        UserAccount inviter = requireUser(currentUser.getEmail());
        requireOnline(inviter);
        Conversation conversation = requireMember(inviter, conversationId);
        requireGroupAdmin(conversation, inviter);
        if (conversation.getType() != ConversationType.GROUP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Members can only be added to private groups.");
        }

        List<UUID> requestedIds = requestedUserIds == null ? List.of() : requestedUserIds;
        Set<UUID> uniqueIds = new HashSet<>(requestedIds);
        List<UserAccount> requestedUsers = users.findAllById(uniqueIds);
        if (requestedUsers.size() != uniqueIds.size()
                || requestedUsers.stream().anyMatch(user -> !user.isEmailVerified())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more selected accounts are unavailable.");
        }

        Set<UUID> currentMemberIds = conversation.getMembers().stream()
                .map(UserAccount::getId)
                .collect(java.util.stream.Collectors.toSet());
        List<UserAccount> newMembers = requestedUsers.stream()
                .filter(user -> !currentMemberIds.contains(user.getId()))
                .toList();
        if (currentMemberIds.size() + newMembers.size() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A group can have at most 50 members.");
        }

        newMembers.forEach(user -> conversation.addMember(user, inviter));
        conversation.touch();
        Conversation saved = conversations.save(conversation);
        ConversationSummary summary = toSummary(saved);
        publishConversationUpdate(saved, summary, List.of());
        return summary;
    }

    @Transactional
    public ConversationSummary removeGroupMember(
            UserAccount currentUser, UUID conversationId, UUID targetUserId) {
        UserAccount actor = requireUser(currentUser.getEmail());
        requireOnline(actor);
        Conversation conversation = requireMember(actor, conversationId);
        requireGroupAdmin(conversation, actor);
        if (conversation.getType() != ConversationType.GROUP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Members can only be removed from private groups.");
        }
        if (actor.getId().equals(targetUserId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use leave group to remove yourself.");
        }

        UserAccount removed = conversation.getMembers().stream()
                .filter(user -> user.getId().equals(targetUserId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group member not found."));
        memberships.deleteById(new ConversationMemberId(conversationId, targetUserId));
        conversation.removeMember(targetUserId);
        conversation.touch();
        ConversationSummary summary = toSummary(conversations.save(conversation));
        publishConversationUpdate(conversation, summary, List.of(removed));
        return summary;
    }

    @Transactional
    public ConversationSummary leaveGroup(UserAccount currentUser, UUID conversationId) {
        UserAccount member = requireUser(currentUser.getEmail());
        requireOnline(member);
        Conversation conversation = requireMember(member, conversationId);
        if (conversation.getType() != ConversationType.GROUP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only leave a private group.");
        }

        boolean wasAdmin = effectiveAdminId(conversation)
                .filter(member.getId()::equals)
                .isPresent();
        memberships.deleteById(new ConversationMemberId(conversationId, member.getId()));
        conversation.removeMember(member.getId());
        if (wasAdmin && conversation.getMemberships().stream().noneMatch(ConversationMember::isGroupAdmin)) {
            conversation.getMemberships().stream()
                    .min(java.util.Comparator.comparing(
                            ConversationMember::getJoinedAt,
                            java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                    .ifPresent(nextAdmin -> nextAdmin.setGroupAdmin(true));
        }
        conversation.touch();
        ConversationSummary summary = toSummary(conversations.save(conversation));
        publishConversationUpdate(conversation, summary, List.of(member));
        return summary;
    }

    @Transactional
    public ConversationSummary updateGroupMemberRole(
            UserAccount currentUser, UUID conversationId, UUID targetUserId, boolean admin) {
        UserAccount actor = requireUser(currentUser.getEmail());
        requireOnline(actor);
        Conversation conversation = requireMember(actor, conversationId);
        requireGroupAdmin(conversation, actor);
        if (conversation.getType() != ConversationType.GROUP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Roles can only be changed in private groups.");
        }
        ConversationMember target = conversation.getMemberships().stream()
                .filter(membership -> membership.getUser().getId().equals(targetUserId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group member not found."));
        if (!admin && target.isGroupAdmin()
                && conversation.getMemberships().stream().filter(ConversationMember::isGroupAdmin).count() <= 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A group must have at least one admin.");
        }
        target.setGroupAdmin(admin);
        conversation.touch();
        ConversationSummary summary = toSummary(conversations.save(conversation));
        publishConversationUpdate(conversation, summary, List.of());
        return summary;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessages(UserAccount currentUser, UUID conversationId) {
        UserAccount member = requireUser(currentUser.getEmail());
        Conversation conversation = requireMember(member, conversationId);
        List<ChatMessage> recent = new ArrayList<>(messages.findByConversation_IdOrderByCreatedAtDesc(
                conversation.getId(), PageRequest.of(0, HISTORY_LIMIT)));
        Collections.reverse(recent);
        Map<UUID, MessageReceiptCounts> receiptCounts = receiptCounts(recent);
        return recent.stream()
                .map(message -> toMessageDto(message, receiptCounts.get(message.getId())))
                .toList();
    }

    @Transactional
    public void sendMessage(String email, UUID conversationId, String content) {
        if (content == null || content.isBlank() || content.length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Messages must contain 1–500 characters.");
        }
        UserAccount sender = requireUser(email);
        Conversation conversation = requireMember(sender, conversationId);
        ChatMessage message = messages.saveAndFlush(new ChatMessage(conversation, sender, content));
        createReceipts(message);
        conversation.touch();
        conversations.save(conversation);

        publishMessage(conversation, toMessageDto(message));
    }

    @Transactional
    public ChatMessageDto sendAttachment(
            UserAccount currentUser, UUID conversationId, MultipartFile file, String caption) {
        String text = caption == null ? "" : caption.trim();
        if (text.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Captions must not exceed 500 characters.");
        }

        UserAccount sender = requireUser(currentUser.getEmail());
        requireOnline(sender);
        Conversation conversation = requireMember(sender, conversationId);
        StoredMedia stored = mediaStorage.storeChatUpload(file);
        try {
            ChatMessage message = new ChatMessage(conversation, sender, text);
            String attachmentName = "DOCUMENT".equals(stored.type())
                    ? mediaStorage.safeDocumentName(file.getOriginalFilename(), stored.mimeType())
                    : null;
            message.setAttachment(stored.key(), stored.type(), stored.mimeType(), attachmentName);
            messages.saveAndFlush(message);
            createReceipts(message);
            conversation.touch();
            conversations.save(conversation);
            ChatMessageDto payload = toMessageDto(message);
            publishMessage(conversation, payload);
            return payload;
        } catch (RuntimeException exception) {
            try {
                mediaStorage.delete(stored.key(), stored.mimeType());
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    @Transactional
    public List<ChatMessageDto> forwardMessage(
            UserAccount currentUser, UUID sourceMessageId, List<UUID> targetConversationIds) {
        UserAccount sender = requireUser(currentUser.getEmail());
        requireOnline(sender);
        ChatMessage source = messages.findById(sourceMessageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found."));
        requireMember(sender, source.getConversation().getId());
        List<UUID> requestedIds = targetConversationIds == null ? List.of() : targetConversationIds;
        Set<UUID> uniqueIds = new HashSet<>(requestedIds);
        if (uniqueIds.isEmpty() || uniqueIds.size() > 10 || uniqueIds.size() != requestedIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose 1–10 different conversations.");
        }

        List<StoredMedia> copiedMedia = new ArrayList<>();
        List<ChatMessageDto> forwardedMessages = new ArrayList<>();
        try {
            for (UUID targetId : requestedIds) {
                Conversation target = requireMember(sender, targetId);
                ChatMessage forwarded = new ChatMessage(target, sender, source.getContent());
                if (source.getAttachmentKey() != null) {
                    StoredMedia copy = mediaStorage.copyChatUpload(
                            source.getAttachmentKey(), source.getAttachmentType(), source.getAttachmentMimeType());
                    copiedMedia.add(copy);
                    forwarded.setAttachment(
                            copy.key(), copy.type(), copy.mimeType(), source.getAttachmentName());
                }
                forwarded.markForwarded();
                messages.saveAndFlush(forwarded);
                createReceipts(forwarded);
                target.touch();
                conversations.save(target);
                ChatMessageDto payload = toMessageDto(forwarded);
                publishMessage(target, payload);
                forwardedMessages.add(payload);
            }
            return forwardedMessages;
        } catch (RuntimeException exception) {
            for (StoredMedia copy : copiedMedia) {
                try {
                    mediaStorage.delete(copy.key(), copy.mimeType());
                } catch (RuntimeException cleanupException) {
                    exception.addSuppressed(cleanupException);
                }
            }
            throw exception;
        }
    }

    @Transactional
    public void markMessageReceipts(
            UserAccount currentUser, UUID conversationId, List<UUID> requestedMessageIds, boolean read) {
        UserAccount recipient = requireUser(currentUser.getEmail());
        requireOnline(recipient);
        Conversation conversation = requireMember(recipient, conversationId);
        List<UUID> messageIds = requestedMessageIds == null ? List.of() : requestedMessageIds;
        Set<UUID> uniqueIds = new HashSet<>(messageIds);
        if (messageIds.isEmpty() || messageIds.size() > 50 || uniqueIds.size() != messageIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose 1–50 messages.");
        }
        List<ChatMessage> requestedMessages = messages.findAllById(uniqueIds);
        if (requestedMessages.size() != uniqueIds.size()
                || requestedMessages.stream().anyMatch(message ->
                        !message.getConversation().getId().equals(conversation.getId()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Messages do not belong to this conversation.");
        }

        Instant now = Instant.now();
        List<ChatMessageReceipt> userReceipts = receipts.findByMessage_IdInAndUser_Id(
                messageIds, recipient.getId());
        Set<UUID> changedMessageIds = new HashSet<>();
        userReceipts.forEach(receipt -> {
            if (read && receipt.getReadAt() == null) {
                receipt.markRead(now);
                changedMessageIds.add(receipt.getMessage().getId());
            } else if (!read && receipt.getDeliveredAt() == null) {
                receipt.markDelivered(now);
                changedMessageIds.add(receipt.getMessage().getId());
            }
        });
        if (changedMessageIds.isEmpty()) {
            return;
        }

        receipts.saveAll(userReceipts);
        Map<UUID, MessageReceiptCounts> updatedCounts = receiptCounts(requestedMessages);
        requestedMessages.stream()
                .filter(message -> changedMessageIds.contains(message.getId()))
                .forEach(message -> afterCommit(() -> messagingTemplate.convertAndSendToUser(
                        message.getSender().getEmail(),
                        "/queue/receipt-updates",
                        updatedCounts.get(message.getId()))));
    }

    @Transactional(readOnly = true)
    public ChatMessage findAttachment(UserAccount currentUser, String attachmentKey) {
        ChatMessage message = messages.findByAttachmentKey(attachmentKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found."));
        UserAccount member = requireUser(currentUser.getEmail());
        requireMember(member, message.getConversation().getId());
        return message;
    }

    private void publishMessage(Conversation conversation, ChatMessageDto payload) {
        Runnable publish = () -> {
            if (conversation.getType() == ConversationType.PUBLIC_GROUP) {
                messagingTemplate.convertAndSend("/topic/public", payload);
            } else {
                conversation.getMembers().forEach(member ->
                        messagingTemplate.convertAndSendToUser(
                                member.getEmail(),
                                "/queue/conversations/" + conversation.getId(),
                                payload));
            }
        };
        afterCommit(publish);
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    @Transactional(readOnly = true)
    public void broadcastTyping(String email, UUID conversationId, boolean typing) {
        UserAccount sender = requireUser(email);
        Conversation conversation = requireMember(sender, conversationId);
        TypingEvent payload = new TypingEvent(conversationId, sender.getDisplayName(), typing);
        if (conversation.getType() == ConversationType.PUBLIC_GROUP) {
            messagingTemplate.convertAndSend("/topic/typing", payload);
        } else {
            conversation.getMembers().stream()
                    .filter(member -> !member.getId().equals(sender.getId()))
                    .forEach(member -> messagingTemplate.convertAndSendToUser(
                            member.getEmail(),
                            "/queue/conversations/" + conversationId + "/typing",
                            payload));
        }
    }

    @Transactional
    public Conversation getOrCreatePublicRoom() {
        return conversations.findFirstByType(ConversationType.PUBLIC_GROUP)
                .orElseGet(() -> conversations.save(
                        new Conversation(ConversationType.PUBLIC_GROUP, "The Lounge")));
    }

    private Conversation requireMember(UserAccount user, UUID conversationId) {
        Conversation conversation = conversations.findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found."));
        if (conversation.getType() == ConversationType.PUBLIC_GROUP) {
            return conversation;
        }
        if (conversation.getMembers().stream().noneMatch(member -> member.getId().equals(user.getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this conversation.");
        }
        return conversation;
    }

    private UserAccount requireUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in again."));
    }

    private void requireOnline(UserAccount user) {
        if (!presenceRegistry.isUserOnline(user.getId())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Connect to chat to use this feature.");
        }
    }

    private ConversationSummary toSummary(Conversation conversation) {
        String latestMessage = messages.findFirstByConversation_IdOrderByCreatedAtDesc(conversation.getId())
                .map(this::messagePreview)
                .orElse("");
        return new ConversationSummary(
                conversation.getId(),
                conversation.getType().name(),
                conversation.getName(),
                conversation.getMemberships().stream()
                        .map(membership -> toMemberSummary(conversation, membership)).toList(),
                latestMessage,
                conversation.getUpdatedAt());
    }

    private MemberSummary toMemberSummary(Conversation conversation, ConversationMember membership) {
        UserAccount user = membership.getUser();
        UserAccount addedBy = membership.getAddedBy();
        return new MemberSummary(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                addedBy == null ? null : addedBy.getDisplayName(),
                membership.getJoinedAt(),
                isGroupAdmin(conversation, membership));
    }

    private Map<UUID, MessageReceiptCounts> receiptCounts(List<ChatMessage> messageList) {
        if (messageList.isEmpty()) {
            return Map.of();
        }
        List<UUID> messageIds = messageList.stream().map(ChatMessage::getId).toList();
        Map<UUID, MessageReceiptCounts> result = new HashMap<>();
        receipts.findReceiptCounts(messageIds)
                .forEach(counts -> result.put(counts.messageId(), counts));
        return result;
    }

    private void createReceipts(ChatMessage message) {
        List<UserAccount> recipientUsers = message.getConversation().getType() == ConversationType.PUBLIC_GROUP
                ? users.findAllById(presenceRegistry.onlineUsers().stream()
                        .map(com.chimilo.chat.dto.OnlineUser::id)
                        .filter(userId -> !userId.equals(message.getSender().getId()))
                        .collect(java.util.stream.Collectors.toSet()))
                : new ArrayList<>(message.getConversation().getMembers());
        List<ChatMessageReceipt> recipients = recipientUsers.stream()
                .filter(user -> !user.getId().equals(message.getSender().getId()))
                .map(user -> new ChatMessageReceipt(message, user))
                .toList();
        receipts.saveAll(recipients);
    }

    private void requireGroupAdmin(Conversation conversation, UserAccount user) {
        if (conversation.getType() != ConversationType.GROUP) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This action is only available in private groups.");
        }
        boolean admin = conversation.getMemberships().stream()
                .filter(membership -> membership.getUser().getId().equals(user.getId()))
                .anyMatch(membership -> isGroupAdmin(conversation, membership));
        if (!admin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only group admins can manage members.");
        }
    }

    private boolean isGroupAdmin(Conversation conversation, ConversationMember membership) {
        if (conversation.getType() != ConversationType.GROUP) {
            return false;
        }
        if (membership.isGroupAdmin()) {
            return true;
        }
        boolean hasAdmin = conversation.getMemberships().stream().anyMatch(ConversationMember::isGroupAdmin);
        return !hasAdmin && effectiveAdminId(conversation)
                .filter(membership.getUser().getId()::equals)
                .isPresent();
    }

    private java.util.Optional<UUID> effectiveAdminId(Conversation conversation) {
        return conversation.getMemberships().stream()
                .filter(ConversationMember::isGroupAdmin)
                .map(membership -> membership.getUser().getId())
                .findFirst()
                .or(() -> conversation.getMemberships().stream()
                        .min(java.util.Comparator.comparing(
                                ConversationMember::getJoinedAt,
                                java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())))
                        .map(membership -> membership.getUser().getId()));
    }

    private void publishConversationUpdate(
            Conversation conversation, ConversationSummary summary, List<UserAccount> additionalRecipients) {
        Set<UUID> notified = new HashSet<>();
        conversation.getMembers().forEach(user -> {
            notified.add(user.getId());
            afterCommit(() -> messagingTemplate.convertAndSendToUser(
                    user.getEmail(), "/queue/conversation-updates", summary));
        });
        additionalRecipients.stream()
                .filter(user -> notified.add(user.getId()))
                .forEach(user -> afterCommit(() -> messagingTemplate.convertAndSendToUser(
                        user.getEmail(), "/queue/conversation-updates", summary)));
    }

    private ContactSummary toContact(UserAccount user) {
        return new ContactSummary(user.getId(), user.getFirstName(), user.getLastName());
    }

    private ChatMessageDto toMessageDto(ChatMessage message) {
        return toMessageDto(message, receiptCounts(List.of(message)).get(message.getId()));
    }

    private ChatMessageDto toMessageDto(ChatMessage message, MessageReceiptCounts counts) {
        return new ChatMessageDto(
                "CHAT",
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getSender().getDisplayName(),
                message.getContent(),
                message.getCreatedAt(),
                message.getAttachmentKey() == null ? null : "/api/media/" + message.getAttachmentKey(),
                message.getAttachmentType(),
                profilePictureUrl(message.getSender()),
                message.getAttachmentName(),
                message.isForwarded(),
                counts == null ? 0 : counts.recipientCount(),
                counts == null ? 0 : counts.deliveredCount(),
                counts == null ? 0 : counts.readCount());
    }

    private String messagePreview(ChatMessage message) {
        if ("IMAGE".equals(message.getAttachmentType())) {
            return "📷 Image";
        }
        if ("VOICE".equals(message.getAttachmentType())) {
            return "🎙 Voice note";
        }
        if ("DOCUMENT".equals(message.getAttachmentType())) {
            return "📄 " + message.getAttachmentName();
        }
        return message.getContent();
    }

    private String profilePictureUrl(UserAccount user) {
        return user.getProfilePictureKey() == null
                ? null
                : "/api/users/" + user.getId() + "/profile-picture";
    }
}
