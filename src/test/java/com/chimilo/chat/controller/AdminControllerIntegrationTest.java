package com.chimilo.chat.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.repository.UserAccountRepository;
import com.chimilo.chat.service.PresenceRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-web;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.mail.username=",
        "spring.mail.password=",
        "app.mail.resend.api-key="
})
@AutoConfigureMockMvc
class AdminControllerIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserAccountRepository users;
    @Autowired
    private PresenceRegistry presenceRegistry;

    private UserAccount admin;

    @BeforeEach
    void setUp() {
        users.deleteAll();
        admin = new UserAccount("Connect", "Admin", "admin@example.test", "hash");
        admin.promoteToAdmin();
        admin = users.saveAndFlush(admin);
    }

    @Test
    void adminCanRenderDashboardAndUserCannotOpenIt() throws Exception {
        String sessionId = "admin-dashboard-online-test";
        presenceRegistry.join(sessionId, admin.getId(), admin.getDisplayName());
        try {
            mockMvc.perform(get("/admin").with(user(admin)))
                    .andExpect(status().isOk())
                    .andExpect(view().name("admin"))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Admin dashboard")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("admin@example.test")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("Connect Admin")))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("online-user-count")));

            mockMvc.perform(get("/admin/online-users").with(user(admin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].displayName").value("Connect Admin"));
        } finally {
            presenceRegistry.leave(sessionId);
        }

        UserAccount regularUser = new UserAccount("Regular", "User", "user@example.test", "hash");
        mockMvc.perform(get("/admin").with(user(regularUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/online-users").with(user(regularUser)))
                .andExpect(status().isForbidden());
    }

    @Test
    void failedVerificationEmailDoesNotLeaveAnUnverifiedAccountBehind() throws Exception {
        String email = "pending@example.test";
        mockMvc.perform(post("/api/auth/register")
                        .with(csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Pending",
                                  "lastName": "Tester",
                                  "email": "pending@example.test",
                                  "password": "a-correct-horse-password",
                                  "confirmPassword": "a-correct-horse-password"
                                }
                                """))
                .andExpect(status().isServiceUnavailable());

        assertFalse(users.existsByEmailIgnoreCase(email));
    }
}
