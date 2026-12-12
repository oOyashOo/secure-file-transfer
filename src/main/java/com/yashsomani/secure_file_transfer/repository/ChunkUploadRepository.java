package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.ChunkUploadSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ChunkUploadRepository extends JpaRepository<ChunkUploadSession, Long> {

    Optional<ChunkUploadSession> findByUploadIdAndOwner(String uploadId, User owner);

    List<ChunkUploadSession> findByExpiresAtBeforeOrCompletedTrue(LocalDateTime cutoff);
}
