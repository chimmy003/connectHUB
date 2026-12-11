package com.chimilo.chat.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.chimilo.chat.dto.AdminDashboardData;
import com.chimilo.chat.dto.AdminUserRow;
import com.chimilo.chat.dto.DailyCount;
import com.chimilo.chat.dto.DashboardStats;
import com.chimilo.chat.dto.OnlineUser;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.Role;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ConversationMemberRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {
    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final DateTimeFormatter CHART_LABEL = DateTimeFormatter.ofPattern("MMM d");

    private final UserAccountRepository users;
    private final ChatMessageRepository messages;
    private final ConversationRepository conversations;
    private final ConversationMemberRepository memberships;
    private final PresenceRegistry presenceRegistry;

    public AdminService(UserAccountRepository users,
                        ChatMessageRepository messages,
                        ConversationRepository conversations,
                        ConversationMemberRepository memberships,
                        PresenceRegistry presenceRegistry) {
        this.users = users;
        this.messages = messages;
        this.conversations = conversations;
        this.memberships = memberships;
        this.presenceRegistry = presenceRegistry;
    }

    @Transactional(readOnly = true)
    public AdminDashboardData dashboard(UserAccount admin) {
        LocalDate today = LocalDate.now(UTC);
        Instant todayStart = today.atStartOfDay(UTC).toInstant();
        Instant tomorrowStart = today.plusDays(1).atStartOfDay(UTC).toInstant();
        List<AdminUserRow> userRows = users.findAdminUserRows(admin.getId());
        List<OnlineUser> onlineUsers = presenceRegistry.onlineUsers();

        DashboardStats stats = new DashboardStats(
                users.count(),
                users.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(todayStart, tomorrowStart),
                users.countByRole(Role.ADMIN),
                messages.count(),
                messages.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(todayStart, tomorrowStart),
                messages.countByConversation_Type(ConversationType.PUBLIC_GROUP),
                messages.countByConversation_Type(ConversationType.DIRECT),
                onlineUsers.size());

        List<DailyCount> messagesByDay = new ArrayList<>();
        List<DailyCount> registrationsByDay = new ArrayList<>();
        for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
            LocalDate day = today.minusDays(daysAgo);
            Instant start = day.atStartOfDay(UTC).toInstant();
            Instant end = day.plusDays(1).atStartOfDay(UTC).toInstant();
            String label = day.format(CHART_LABEL);
            messagesByDay.add(new DailyCount(label,
                    messages.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end)));
            registrationsByDay.add(new DailyCount(label,
                    users.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(start, end)));
        }

        List<AdminUserRow> mostActive = userRows.stream()
                .filter(row -> row.messagesSent() > 0)
                .sorted(Comparator.comparingLong(AdminUserRow::messagesSent).reversed())
                .limit(5)
                .toList();
        return new AdminDashboardData(stats, messagesByDay, registrationsByDay, mostActive, userRows, onlineUsers);
    }

    @Transactional(readOnly = true)
    public List<OnlineUser> onlineUsers() {
        return presenceRegistry.onlineUsers();
    }

    @Transactional
    public void deleteUser(UUID userId, UUID adminId) {
        if (userId.equals(adminId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot delete your own account.");
        }

        users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        // Remove direct conversations as a unit so no orphaned private history remains.
        List<UUID> directConversationIds = memberships.findConversationIds(userId, ConversationType.DIRECT);
        messages.deleteBySender_Id(userId);
        if (!directConversationIds.isEmpty()) {
            messages.deleteByConversationIds(directConversationIds);
        }

        memberships.clearAddedBy(userId);
        memberships.deleteForUser(userId);
        if (!directConversationIds.isEmpty()) {
            memberships.deleteForConversations(directConversationIds);
            conversations.deleteAllByIdInBatch(directConversationIds);
        }
        users.deleteAccountById(userId);
        users.flush();
    }
}
