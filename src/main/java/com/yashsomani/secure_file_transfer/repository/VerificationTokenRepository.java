package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.VerificationToken;
import com.yashsomani.secure_file_transfer.entity.VerificationToken.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Optional;

public interface VerificationTokenRepository extends JpaRepository<VerificationToken, Long> {

    Optional<VerificationToken> findByTokenHashAndTokenType(String tokenHash, TokenType tokenType);

    void deleteByUserAndTokenType(User user, TokenType tokenType);

    long deleteByExpiresAtBefore(LocalDateTime cutoff);
}
