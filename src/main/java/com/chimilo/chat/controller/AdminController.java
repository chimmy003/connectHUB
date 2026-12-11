package com.chimilo.chat.controller;

import java.util.List;
import java.util.UUID;

import com.chimilo.chat.dto.AdminDashboardData;
import com.chimilo.chat.dto.DailyCount;
import com.chimilo.chat.dto.OnlineUser;
import com.chimilo.chat.model.UserAccount;
import com.chimilo.chat.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class AdminController {
    private final AdminService adminService;
    private final SecurityContextLogoutHandler logoutHandler;

    public AdminController(AdminService adminService, SecurityContextLogoutHandler logoutHandler) {
        this.adminService = adminService;
        this.logoutHandler = logoutHandler;
    }

    @GetMapping("/admin")
    public String dashboard(@AuthenticationPrincipal UserAccount admin, Model model) {
        AdminDashboardData dashboard = adminService.dashboard(admin);
        model.addAttribute("dashboard", dashboard);
        model.addAttribute("stats", dashboard.stats());
        model.addAttribute("maxMessages", maxCount(dashboard.messagesByDay()));
        model.addAttribute("maxRegistrations", maxCount(dashboard.registrationsByDay()));
        return "admin";
    }

    @GetMapping("/admin/online-users")
    @ResponseBody
    public List<OnlineUser> onlineUsers() {
        return adminService.onlineUsers();
    }

    @PostMapping("/admin/users/{id}/delete")
    public String deleteUser(@PathVariable UUID id,
                             @AuthenticationPrincipal UserAccount admin,
                             RedirectAttributes redirectAttributes) {
        try {
            adminService.deleteUser(id, admin.getId());
            redirectAttributes.addFlashAttribute("successMessage", "The user and their private data were deleted.");
        } catch (ResponseStatusException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getReason());
        }
        return "redirect:/admin";
    }

    @PostMapping("/admin/logout")
    public String logout(Authentication authentication,
                         HttpServletRequest request,
                         HttpServletResponse response) {
        logoutHandler.logout(request, response, authentication);
        return "redirect:/";
    }

    private long maxCount(java.util.List<DailyCount> counts) {
        return counts.stream().mapToLong(DailyCount::count).max().orElse(0);
    }
}
