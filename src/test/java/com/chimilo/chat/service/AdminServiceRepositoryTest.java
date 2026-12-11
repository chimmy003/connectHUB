package com.chimilo.chat.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.chimilo.chat.model.ChatMessage;
import com.chimilo.chat.model.Conversation;
import com.chimilo.chat.model.ConversationType;
import com.chimilo.chat.model.Role;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.ChatMessageRepository;
import com.chimilo.chat.repository.ConversationMemberRepository;
import com.chimilo.chat.repository.ConversationRepository;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.PresenceRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-dashboard;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({AdminService.class, PresenceRegistry.class})
class AdminServiceRepositoryTest {
    @Autowired
    private UserAccountRepository users;
    @Autowired
    private ChatMessageRepository messages;
    @Autowired
    private ConversationRepository conversations;
    @Autowired
    private ConversationMemberRepository memberships;
    @Autowired
    private AdminService adminService;
    @Autowired
    private PresenceRegistry presenceRegistry;

    private UserAccount admin;
    private UserAccount member;

    @BeforeEach
    void setUp() {
        admin = new UserAccount("Chimilo", "Admin", "admin@example.test", "hash");
        admin.promoteToAdmin();
        admin = users.saveAndFlush(admin);
        member = users.saveAndFlush(new UserAccount("Asha", "Musa", "asha@example.test", "hash"));
    }

    @Test
    void dashboardCountsMessagesWithoutReturningMessageContent() {
        Conversation publicRoom = new Conversation(ConversationType.PUBLIC_GROUP, "Public");
        publicRoom.addMember(admin);
        publicRoom = conversations.saveAndFlush(publicRoom);
        messages.saveAndFlush(new ChatMessage(publicRoom, member, "private text must not be in dashboard data"));

        var dashboard = adminService.dashboard(admin);

        assertThat(dashboard.stats().totalUsers()).isEqualTo(2);
        assertThat(dashboard.stats().totalAdmins()).isEqualTo(1);
        assertThat(dashboard.stats().publicMessages()).isEqualTo(1);
        assertThat(dashboard.users()).extracting("messagesSent").containsExactlyInAnyOrder(1L, 0L);
        assertThat(dashboard.toString()).doesNotContain("private text must not be in dashboard data");
    }

    @Test
    void deletionRemovesMessagesAndMembershipsBeforeRemovingUser() {
        Conversation direct = new Conversation(ConversationType.DIRECT, null);
        direct.addMember(admin);
        direct.addMember(member);
        direct = conversations.saveAndFlush(direct);
        UUID directId = direct.getId();
        messages.saveAndFlush(new ChatMessage(direct, admin, "private history"));
        messages.saveAndFlush(new ChatMessage(direct, member, "private reply"));

        Conversation group = new Conversation(ConversationType.GROUP, "Study group");
        group.addMember(admin);
        group.addMember(member, admin);
        group = conversations.saveAndFlush(group);
        UUID groupId = group.getId();
        messages.saveAndFlush(new ChatMessage(group, member, "group message"));

        adminService.deleteUser(member.getId(), admin.getId());

        assertThat(users.existsById(member.getId())).isFalse();
        assertThat(messages.countByConversation_Type(ConversationType.DIRECT)).isZero();
        assertThat(messages.countByConversation_Type(ConversationType.GROUP)).isZero();
        assertThat(conversations.existsById(directId)).isFalse();
        assertThat(conversations.existsById(groupId)).isTrue();
        assertThat(memberships.findConversationIds(member.getId(), ConversationType.GROUP)).isEmpty();
        assertThat(messages.count()).isZero();
    }

    @Test
    void adminRoleGrantsAdminAuthorityAndUserRemainsRegular() {
        assertThat(admin.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
        assertThat(member.getRole()).isEqualTo(Role.USER);
        assertThat(member.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void dashboardCountsUniqueOnlineUsersAndIncludesTheirNames() {
        presenceRegistry.join("member-session-one", member.getId(), member.getDisplayName());
        presenceRegistry.join("member-session-two", member.getId(), member.getDisplayName());

        var dashboard = adminService.dashboard(admin);

        assertThat(dashboard.stats().onlineUsers()).isEqualTo(1);
        assertThat(dashboard.onlineUsers()).extracting("displayName").containsExactly("Asha Musa");
        presenceRegistry.leave("member-session-one");
        presenceRegistry.leave("member-session-two");
    }
}
