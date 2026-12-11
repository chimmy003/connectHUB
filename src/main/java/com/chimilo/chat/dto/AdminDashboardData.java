package com.chimilo.chat.dto;

import java.util.List;

public record AdminDashboardData(
        DashboardStats stats,
        List<DailyCount> messagesByDay,
        List<DailyCount> registrationsByDay,
        List<AdminUserRow> mostActiveUsers,
        List<AdminUserRow> users,
        List<OnlineUser> onlineUsers) {
}
