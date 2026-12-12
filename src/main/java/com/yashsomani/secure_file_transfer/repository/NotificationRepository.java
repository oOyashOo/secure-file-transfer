package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.AppNotification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository
        extends JpaRepository<AppNotification, Long> {

    List<AppNotification> findTop100ByRecipientOrderByCreatedAtDesc(
            User recipient);

    Page<AppNotification> findByRecipientOrderByCreatedAtDesc(
            User recipient, Pageable pageable);

    List<AppNotification> findByRecipientAndIsReadFalseOrderByCreatedAtDesc(
            User recipient);

    long countByRecipientAndIsReadFalse(User recipient);
}
