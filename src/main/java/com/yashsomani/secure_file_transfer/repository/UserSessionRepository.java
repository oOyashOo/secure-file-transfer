package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    Optional<UserSession> findBySessionId(String sessionId);

    List<UserSession> findByUserAndRevokedFalseOrderByLastAccessedAtDesc(User user);

    Optional<UserSession> findByIdAndUser(Long id, User user);

    @Modifying
    @Query("UPDATE UserSession s SET s.revoked = true WHERE s.user = :user AND s.revoked = false")
    int revokeAllForUser(@Param("user") User user);

    @Modifying
    @Query("UPDATE UserSession s SET s.revoked = true WHERE s.user = :user AND s.sessionId <> :keepSessionId AND s.revoked = false")
    int revokeOtherSessionsForUser(@Param("user") User user, @Param("keepSessionId") String keepSessionId);
}
