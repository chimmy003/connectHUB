package com.chimilo.chat.controller;

import java.util.UUID;
import java.nio.charset.StandardCharsets;

import com.chimilo.chat.model.ApiModels.ChatMessageDto;
import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.service.ConversationService;
import com.chimilo.chat.service.MediaStorageService;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Validated
@RestController
@RequestMapping("/api")
public class ConversationMediaController {
    private final ConversationService conversations;
    private final MediaStorageService mediaStorage;

    public ConversationMediaController(
            ConversationService conversations, MediaStorageService mediaStorage) {
        this.conversations = conversations;
        this.mediaStorage = mediaStorage;
    }

    @PostMapping(
            value = "/conversations/{conversationId}/media",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ChatMessageDto upload(
            @AuthenticationPrincipal UserAccount account,
            @PathVariable UUID conversationId,
            @RequestParam("file") @NotNull MultipartFile file,
            @RequestParam(value = "caption", required = false) String caption) {
        return conversations.sendAttachment(account, conversationId, file, caption);
    }

    @GetMapping("/media/{attachmentKey}")
    public ResponseEntity<Resource> getAttachment(
            @AuthenticationPrincipal UserAccount account,
            @PathVariable String attachmentKey) {
        ChatMessage message = conversations.findAttachment(account, attachmentKey);
        if (message.getAttachmentMimeType() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Media file not found.");
        }
        ContentDisposition disposition = "DOCUMENT".equals(message.getAttachmentType())
                ? ContentDisposition.attachment()
                        .filename(message.getAttachmentName(), StandardCharsets.UTF_8)
                        .build()
                : ContentDisposition.inline().build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(message.getAttachmentMimeType()))
                .cacheControl(CacheControl.noCache().cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(mediaStorage.load(message.getAttachmentKey(), message.getAttachmentMimeType()));
    }
}
