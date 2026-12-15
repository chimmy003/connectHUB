package com.chimilo.chat.service;

import java.util.UUID;

import com.chimilo.chat.dto.StoredMedia;
import com.chimilo.chat.model.ApiModels.ProfilePictureResponse;
import com.chimilo.chat.model.ApiModels.UpdateProfileRequest;
import com.chimilo.chat.model.ApiModels.UserProfile;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProfileService {
    private final UserAccountRepository users;
    private final MediaStorageService mediaStorage;
    private final PresenceRegistry presenceRegistry;

    public ProfileService(UserAccountRepository users, MediaStorageService mediaStorage,
                          PresenceRegistry presenceRegistry) {
        this.users = users;
        this.mediaStorage = mediaStorage;
        this.presenceRegistry = presenceRegistry;
    }

    @Transactional
    public UserProfile updateProfile(UserAccount authenticatedUser, UpdateProfileRequest request) {
        UserAccount user = users.findById(authenticatedUser.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Please sign in again."));
        user.updateName(request.firstName().trim(), request.lastName().trim());
        users.saveAndFlush(user);
        presenceRegistry.updateDisplayName(user.getId(), user.getDisplayName());
        return new UserProfile(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole().name(),
                user.getProfilePictureKey() == null
                        ? null
                        : "/api/users/" + user.getId() + "/profile-picture",
                user.isEmailVerified(),
                user.getCreatedAt());
    }

    @Transactional
    public ProfilePictureResponse updatePicture(UserAccount authenticatedUser, MultipartFile file) {
        UserAccount user = users.findById(authenticatedUser.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Please sign in again."));
        StoredMedia stored = mediaStorage.storeProfilePicture(file);
        String oldKey = user.getProfilePictureKey();
        String oldMimeType = user.getProfilePictureMimeType();
        try {
            user.updateProfilePicture(stored.key(), stored.mimeType());
            users.saveAndFlush(user);
            if (oldKey != null) {
                mediaStorage.delete(oldKey, oldMimeType);
            }
        } catch (RuntimeException exception) {
            try {
                mediaStorage.delete(stored.key(), stored.mimeType());
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
        return new ProfilePictureResponse(profilePictureUrl(user));
    }

    @Transactional(readOnly = true)
    public StoredMedia getPicture(UUID userId) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (user.getProfilePictureKey() == null || user.getProfilePictureMimeType() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile picture not found.");
        }
        return new StoredMedia(user.getProfilePictureKey(), "PROFILE", user.getProfilePictureMimeType());
    }

    private String profilePictureUrl(UserAccount user) {
        return "/api/users/" + user.getId() + "/profile-picture";
    }
}
