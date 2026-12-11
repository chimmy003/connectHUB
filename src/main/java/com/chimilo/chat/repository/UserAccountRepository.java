package com.chimilo.chat.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.chimilo.chat.dto.AdminUserRow;
import com.chimilo.chat.model.Role;
import com.chimilo.chat.model.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<UserAccount> findByVerificationTokenHash(String tokenHash);

    Optional<UserAccount> findByPasswordResetTokenHash(String tokenHash);

    List<UserAccount> findAllByEmailVerifiedTrueAndIdNotOrderByFirstNameAscLastNameAsc(UUID id);

    long countByRole(Role role);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant start, Instant end);

    @Modifying
    @Query("delete from UserAccount user where user.id = :userId")
    int deleteAccountById(@Param("userId") UUID userId);

    @Query("""
            select new com.chimilo.chat.dto.AdminUserRow(
                user.id, user.firstName, user.lastName, user.email, user.role, user.createdAt,
                count(message.id), user.id = :currentUserId)
            from UserAccount user
            left join ChatMessage message on message.sender.id = user.id
            group by user.id, user.firstName, user.lastName, user.email, user.role, user.createdAt
            order by user.createdAt desc
            """)
    List<AdminUserRow> findAdminUserRows(@Param("currentUserId") UUID currentUserId);
}
