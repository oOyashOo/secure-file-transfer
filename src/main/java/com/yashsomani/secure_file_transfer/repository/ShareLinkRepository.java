package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.ShareLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {

    @Query("""
        SELECT sl FROM ShareLink sl
        JOIN FETCH sl.file
        JOIN FETCH sl.owner
        WHERE sl.tokenHash = :tokenHash
        """)
    Optional<ShareLink> findWithFileByTokenHash(@Param("tokenHash") String tokenHash);

    List<ShareLink> findByOwnerOrderByCreatedAtDesc(User owner);

    Optional<ShareLink> findByIdAndOwner(Long id, User owner);

    void deleteByFile(FileMetadata file);
}
