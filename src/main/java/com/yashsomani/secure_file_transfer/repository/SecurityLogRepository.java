package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.entity.SecurityActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SecurityLogRepository extends JpaRepository<SecurityActivityLog, Long> {

    List<SecurityActivityLog> findTop100ByActorEmailIgnoreCaseOrderByCreatedAtDesc(String actorEmail);

    List<SecurityActivityLog> findTop100ByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
            String actorEmail,
            String action
    );

    Page<SecurityActivityLog> findByActorEmailIgnoreCaseOrderByCreatedAtDesc(
            String actorEmail,
            Pageable pageable
    );

    Page<SecurityActivityLog> findByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
            String actorEmail,
            String action,
            Pageable pageable
    );

    List<SecurityActivityLog> findTop100ByFileIdOrderByCreatedAtDesc(Long fileId);

    List<SecurityActivityLog> findTop8ByActorEmailIgnoreCaseOrderByCreatedAtDesc(String actorEmail);

    @Query("""
        SELECT l.createdAt FROM SecurityActivityLog l
        WHERE LOWER(l.actorEmail) = LOWER(:email)
          AND l.action = :action
          AND l.createdAt >= :since
        """)
    List<LocalDateTime> findTimestampsByActorAndActionSince(
            @Param("email") String email,
            @Param("action") String action,
            @Param("since") LocalDateTime since
    );

    long deleteByCreatedAtBefore(LocalDateTime cutoff);
}
