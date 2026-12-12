package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.TwoFactorRecoveryCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TwoFactorRecoveryCodeRepository extends JpaRepository<TwoFactorRecoveryCode, Long> {

    List<TwoFactorRecoveryCode> findByUserAndUsedFalse(User user);

    long countByUserAndUsedFalse(User user);

    void deleteByUser(User user);
}
