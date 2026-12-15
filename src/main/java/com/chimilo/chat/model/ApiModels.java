package com.chimilo.chat.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ApiModels {
    private ApiModels() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Size(min = 12, max = 72) String confirmPassword) {
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {
    }

    public record VerificationRequest(@NotBlank String token) {
    }

    public record EmailRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record PasswordResetRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record CompletePasswordResetRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Size(min = 12, max = 72) String confirmPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 12, max = 72) String newPassword,
            @NotBlank @Size(min = 12, max = 72) String confirmPassword) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName) {
    }

    public record CreateDirectRequest(@NotNull UUID userId) {
    }

    public record CreateGroupRequest(
            @NotBlank @Size(max = 80) String name,
            @Size(max = 49) List<@NotNull UUID> userIds) {
    }

    public record AddGroupMembersRequest(@NotEmpty @Size(max = 49) List<@NotNull UUID> userIds) {
    }

    public record GroupMemberRoleRequest(@NotNull Boolean admin) {
    }

    public record ChatMessageRequest(
            @NotNull UUID conversationId,
            @NotBlank @Size(max = 500) String content) {
    }

    public record MessageReceiptRequest(@NotEmpty @Size(max = 50) List<@NotNull UUID> messageIds) {
    }

    public record ForwardMessageRequest(@NotEmpty @Size(max = 10) List<@NotNull UUID> conversationIds) {
    }

    public record UserProfile(
            UUID id,
            String firstName,
            String lastName,
            String email,
            String role,
            String profilePictureUrl,
            boolean emailVerified,
            Instant createdAt) {
    }

    public record ContactSummary(UUID id, String firstName, String lastName) {
    }

    public record MemberSummary(
            UUID id,
            String firstName,
            String lastName,
            String addedByName,
            Instant joinedAt,
            boolean admin) {
    }

    public record ConversationSummary(
            UUID id,
            String type,
            String name,
            List<MemberSummary> members,
            String lastMessage,
            Instant updatedAt) {
    }

    public record ChatMessageDto(
            String type,
            UUID id,
            UUID conversationId,
            UUID senderId,
            String senderName,
            String content,
            Instant timestamp,
            String attachmentUrl,
            String attachmentType,
            String senderProfilePictureUrl,
            String attachmentName,
            boolean forwarded,
            long recipientCount,
            long deliveredCount,
            long readCount) {
        public static ChatMessageDto system(String type, UUID conversationId, UserAccount user) {
            return new ChatMessageDto(
                    type, null, conversationId, user.getId(), user.getDisplayName(), "", Instant.now(),
                    null, null, profilePictureUrl(user), null, false, 0, 0, 0);
        }

        private static String profilePictureUrl(UserAccount user) {
            return user.getProfilePictureKey() == null
                    ? null
                    : "/api/users/" + user.getId() + "/profile-picture";
        }
    }

    public record ProfilePictureResponse(String profilePictureUrl) {
    }

    public record StatusResponse(String message) {
    }

    public record CsrfPayload(String headerName, String token) {
    }

    public record ErrorResponse(String message) {
    }
}
