package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.entity.SecurityActivityLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SecurityLogRepository extends JpaRepository<SecurityActivityLog, Long> {

    List<SecurityActivityLog> findTop100ByActorEmailIgnoreCaseOrderByCreatedAtDesc(String actorEmail);

    List<SecurityActivityLog> findTop100ByActorEmailIgnoreCaseAndActionOrderByCreatedAtDesc(
            String actorEmail,
            String action
    );
}
