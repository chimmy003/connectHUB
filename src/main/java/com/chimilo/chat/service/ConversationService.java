package com.chimilo.chat.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.ApiModels.ContactSummary;
import com.chimilo.chat.model.ApiModels.MemberSummary;
import com.chimilo.chat.model.ApiModels.ConversationSummary;
import com.chimilo.chat.model.ConversationMember;
import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.TypingEvent;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.dto.StoredMedia;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ConversationService {
    private static final int HISTORY_LIMIT = 50;

    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final UserAccountRepository users;
    private final SimpMessagingTemplate messagingTemplate;
    private final MediaStorageService mediaStorage;

    public ConversationService(ConversationRepository conversations,
                               ChatMessageRepository messages,
                               UserAccountRepository users,
                               SimpMessagingTemplate messagingTemplate,
                               MediaStorageService mediaStorage) {
        this.conversations = conversations;
        this.messages = messages;
        this.users = users;
        this.messagingTemplate = messagingTemplate;
        this.mediaStorage = mediaStorage;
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
        return toSummary(conversations.save(conversation));
    }

    @Transactional
    public ConversationSummary addGroupMembers(
            UserAccount currentUser, UUID conversationId, List<UUID> requestedUserIds) {
        UserAccount inviter = requireUser(currentUser.getEmail());
        Conversation conversation = requireMember(inviter, conversationId);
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
        newMembers.forEach(user -> messagingTemplate.convertAndSendToUser(
                user.getEmail(), "/queue/conversation-updates", summary));
        return summary;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessages(UserAccount currentUser, UUID conversationId) {
        UserAccount member = requireUser(currentUser.getEmail());
        Conversation conversation = requireMember(member, conversationId);
        List<ChatMessage> recent = new ArrayList<>(messages.findByConversation_IdOrderByCreatedAtDesc(
                conversation.getId(), PageRequest.of(0, HISTORY_LIMIT)));
        Collections.reverse(recent);
        return recent.stream().map(this::toMessageDto).toList();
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
        Conversation conversation = requireMember(sender, conversationId);
        StoredMedia stored = mediaStorage.storeChatUpload(file);
        try {
            ChatMessage message = new ChatMessage(conversation, sender, text);
            message.setAttachment(stored.key(), stored.type(), stored.mimeType());
            messages.saveAndFlush(message);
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

    @Transactional(readOnly = true)
    public ChatMessage findAttachment(UserAccount currentUser, String attachmentKey) {
        ChatMessage message = messages.findByAttachmentKey(attachmentKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found."));
        UserAccount member = requireUser(currentUser.getEmail());
        requireMember(member, message.getConversation().getId());
        return message;
    }

    private void publishMessage(Conversation conversation, ChatMessageDto payload) {
        if (conversation.getType() == ConversationType.PUBLIC_GROUP) {
            messagingTemplate.convertAndSend("/topic/public", payload);
        } else {
            conversation.getMembers().forEach(member ->
                    messagingTemplate.convertAndSendToUser(
                            member.getEmail(),
                            "/queue/conversations/" + conversation.getId(),
                            payload));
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

    private ConversationSummary toSummary(Conversation conversation) {
        String latestMessage = messages.findFirstByConversation_IdOrderByCreatedAtDesc(conversation.getId())
                .map(this::messagePreview)
                .orElse("");
        return new ConversationSummary(
                conversation.getId(),
                conversation.getType().name(),
                conversation.getName(),
                conversation.getMemberships().stream().map(this::toMemberSummary).toList(),
                latestMessage,
                conversation.getUpdatedAt());
    }

    private MemberSummary toMemberSummary(ConversationMember membership) {
        UserAccount user = membership.getUser();
        UserAccount addedBy = membership.getAddedBy();
        return new MemberSummary(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                addedBy == null ? null : addedBy.getDisplayName(),
                membership.getJoinedAt());
    }

    private ContactSummary toContact(UserAccount user) {
        return new ContactSummary(user.getId(), user.getFirstName(), user.getLastName());
    }

    private ChatMessageDto toMessageDto(ChatMessage message) {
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
                profilePictureUrl(message.getSender()));
    }

    private String messagePreview(ChatMessage message) {
        if ("IMAGE".equals(message.getAttachmentType())) {
            return "📷 Image";
        }
        if ("VOICE".equals(message.getAttachmentType())) {
            return "🎙 Voice note";
        }
        return message.getContent();
    }

    private String profilePictureUrl(UserAccount user) {
        return user.getProfilePictureKey() == null
                ? null
                : "/api/users/" + user.getId() + "/profile-picture";
    }
}
