package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.entity.FileShare;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FileShareRepository extends JpaRepository<FileShare, Long> {

    List<FileShare> findByRecipientAndRevokedFalseOrderBySharedAtDesc(User recipient);

    List<FileShare> findBySenderAndRevokedFalseOrderBySharedAtDesc(User sender);

    List<FileShare> findBySenderOrderBySharedAtDesc(User sender);

    @Query("""
        SELECT s FROM FileShare s
        JOIN FETCH s.file
        JOIN FETCH s.sender
        JOIN FETCH s.recipient
        WHERE s.revoked = false
          AND s.expiryNotified = false
          AND s.expiresAt IS NOT NULL
          AND s.expiresAt <= :now
        """)
    List<FileShare> findExpiredUnnotifiedShares(@Param("now") LocalDateTime now);

    Optional<FileShare> findByIdAndRecipientAndRevokedFalse(
            Long id, User recipient
    );

    /**
     * Fetches a share together with its file in a single query so the file
     * association is initialized before the transaction closes. This keeps
     * {@code spring.jpa.open-in-view=false} safe for the shared-download path.
     */
    @org.springframework.data.jpa.repository.Query(
            "SELECT fs FROM FileShare fs "
                    + "JOIN FETCH fs.file f "
                    + "WHERE fs.id = :id "
                    + "AND fs.recipient = :recipient "
                    + "AND fs.revoked = false"
    )
    Optional<FileShare> findWithFileByIdAndRecipientAndRevokedFalse(
            Long id, User recipient
    );

    boolean existsByFileAndRecipientAndRevokedFalse(
            FileMetadata file, User recipient
    );

    @Query("""
        SELECT COUNT(s) > 0 FROM FileShare s
        WHERE s.file = :file
          AND s.recipient = :recipient
          AND s.revoked = false
          AND (s.expiresAt IS NULL OR s.expiresAt > :now)
        """)
    boolean existsActiveShare(
            @Param("file") FileMetadata file,
            @Param("recipient") User recipient,
            @Param("now") LocalDateTime now
    );

    @Query("""
        SELECT COUNT(s) > 0 FROM FileShare s
        WHERE s.file = :file
          AND s.revoked = false
          AND (s.expiresAt IS NULL OR s.expiresAt > :now)
        """)
    boolean existsAnyActiveShareForFile(
            @Param("file") FileMetadata file,
            @Param("now") LocalDateTime now
    );

    @Query("""
        SELECT COUNT(s) FROM FileShare s
        WHERE s.sender = :sender
          AND s.revoked = false
          AND (s.expiresAt IS NULL OR s.expiresAt > :now)
        """)
    long countActiveSharesBySender(@Param("sender") User sender, @Param("now") LocalDateTime now);

    @Query("""
        SELECT COUNT(DISTINCT s.file.id) FROM FileShare s
        WHERE s.sender = :sender
          AND s.revoked = false
          AND (s.expiresAt IS NULL OR s.expiresAt > :now)
        """)
    long countDistinctSharedFilesBySender(@Param("sender") User sender, @Param("now") LocalDateTime now);

    @Query("""
        SELECT COUNT(s) FROM FileShare s
        WHERE s.recipient = :recipient
          AND s.revoked = false
          AND (s.expiresAt IS NULL OR s.expiresAt > :now)
        """)
    long countActiveSharesByRecipient(@Param("recipient") User recipient, @Param("now") LocalDateTime now);

    void deleteByFile(FileMetadata file);
}
