
package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.AppNotification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository
        extends JpaRepository<AppNotification, Long> {

    List<AppNotification> findByRecipientOrderByCreatedAtDesc(
            User recipient);

    List<AppNotification> findByRecipientAndIsReadFalseOrderByCreatedAtDesc(
            User recipient);

    long countByRecipientAndIsReadFalse(User recipient);
}

