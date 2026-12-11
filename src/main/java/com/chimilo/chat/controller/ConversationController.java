package com.chimilo.chat.controller;

import java.util.List;
import java.util.UUID;

import com.chimilo.chat.model.ApiModels.ContactSummary;
import com.chimilo.chat.model.ApiModels.ConversationSummary;
import com.chimilo.chat.model.ApiModels.CreateDirectRequest;
import com.chimilo.chat.model.ApiModels.CreateGroupRequest;
import com.chimilo.chat.model.ApiModels.AddGroupMembersRequest;
import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.service.ConversationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ConversationController {
    private final ConversationService conversations;

    public ConversationController(ConversationService conversations) {
        this.conversations = conversations;
    }

    @GetMapping("/conversations")
    public List<ConversationSummary> getConversations(
            @AuthenticationPrincipal UserAccount account) {
        return conversations.getConversations(account);
    }

    @GetMapping("/contacts")
    public List<ContactSummary> getContacts(@AuthenticationPrincipal UserAccount account) {
        return conversations.getContacts(account);
    }

    @PostMapping("/conversations/direct")
    public ConversationSummary createDirect(
            @AuthenticationPrincipal UserAccount account,
            @Valid @RequestBody CreateDirectRequest request) {
        return conversations.createDirect(account, request.userId());
    }

    @PostMapping("/conversations/groups")
    public ConversationSummary createGroup(
            @AuthenticationPrincipal UserAccount account,
            @Valid @RequestBody CreateGroupRequest request) {
        return conversations.createGroup(account, request.name(), request.userIds());
    }

    @PostMapping("/conversations/{conversationId}/members")
    public ConversationSummary addGroupMembers(
            @AuthenticationPrincipal UserAccount account,
            @PathVariable UUID conversationId,
            @Valid @RequestBody AddGroupMembersRequest request) {
        return conversations.addGroupMembers(account, conversationId, request.userIds());
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public List<ChatMessageDto> getMessages(
            @AuthenticationPrincipal UserAccount account,
            @PathVariable UUID conversationId) {
        return conversations.getMessages(account, conversationId);
    }
}
