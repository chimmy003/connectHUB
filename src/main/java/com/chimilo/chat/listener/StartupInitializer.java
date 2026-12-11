package com.chimilo.chat.listener;

import com.chimilo.chat.service.ConversationService;
import com.chimilo.chat.model.Role;
import com.chimilo.chat.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class StartupInitializer implements ApplicationRunner {
    private final ConversationService conversations;
    private final UserAccountRepository users;
    private final String adminEmail;

    public StartupInitializer(ConversationService conversations,
                              UserAccountRepository users,
                              @Value("${app.admin-email}") String adminEmail) {
        this.conversations = conversations;
        this.users = users;
        this.adminEmail = adminEmail;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        conversations.getOrCreatePublicRoom();
        users.findByEmailIgnoreCase(adminEmail).ifPresent(user -> {
            if (user.getRole() != Role.ADMIN) {
                user.promoteToAdmin();
                users.save(user);
            }
        });
    }
}
