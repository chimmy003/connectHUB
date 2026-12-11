package com.chimilo.chat.dto;

public record DashboardStats(
        long totalUsers,
        long newUsersToday,
        long totalAdmins,
        long totalMessages,
        long messagesToday,
        long publicMessages,
        long directMessages,
        long onlineUsers) {
}
