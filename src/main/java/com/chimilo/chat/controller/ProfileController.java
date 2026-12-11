package com.chimilo.chat.controller;

import java.util.UUID;

import com.chimilo.chat.dto.StoredMedia;
import com.chimilo.chat.model.ApiModels.ProfilePictureResponse;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.service.MediaStorageService;
import com.chimilo.chat.service.ProfileService;
import jakarta.validation.constraints.NotNull;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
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

@Validated
@RestController
@RequestMapping("/api")
public class ProfileController {
    private final ProfileService profiles;
    private final MediaStorageService mediaStorage;

    public ProfileController(ProfileService profiles, MediaStorageService mediaStorage) {
        this.profiles = profiles;
        this.mediaStorage = mediaStorage;
    }

    @PostMapping(value = "/profile-picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfilePictureResponse uploadProfilePicture(
            @AuthenticationPrincipal UserAccount account,
            @RequestParam("file") @NotNull MultipartFile file) {
        return profiles.updatePicture(account, file);
    }

    @GetMapping("/users/{userId}/profile-picture")
    public ResponseEntity<Resource> getProfilePicture(@PathVariable UUID userId) {
        StoredMedia picture = profiles.getPicture(userId);
        return inlineMedia(picture);
    }

    private ResponseEntity<Resource> inlineMedia(StoredMedia media) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.mimeType()))
                .cacheControl(CacheControl.noCache().cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .body(mediaStorage.load(media.key(), media.mimeType()));
    }
}
