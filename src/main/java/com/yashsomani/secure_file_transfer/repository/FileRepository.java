package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.Folder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FileRepository extends JpaRepository<FileMetadata, Long> {

    List<FileMetadata> findByOwnerAndDeletedFalseOrderByUploadedAtDesc(User owner);

    List<FileMetadata> findByOwnerOrderByUploadedAtDesc(User owner);

    List<FileMetadata> findByOwnerAndDeletedTrueOrderByDeletedAtDesc(User owner);

    Optional<FileMetadata> findByIdAndOwner(Long id, User owner);

    Optional<FileMetadata> findByIdAndOwnerAndDeletedFalse(Long id, User owner);

    Optional<FileMetadata> findByEncryptedFilename(String encryptedFilename);

    List<FileMetadata> findByOwnerAndSha256HashAndDeletedFalse(User owner, String sha256Hash);

    List<FileMetadata> findByOwnerAndFolder(User owner, Folder folder);

    void deleteByIdAndOwner(Long id, User owner);

    @Query("""
        SELECT f FROM FileMetadata f
        WHERE f.owner = :owner
          AND f.deleted = :deleted
          AND (:query IS NULL OR LOWER(f.originalFilename) LIKE LOWER(CONCAT('%', :query, '%')))
          AND (:folderId IS NULL OR (:folderId = -1L AND f.folder IS NULL) OR f.folder.id = :folderId)
          AND (:fromDate IS NULL OR f.uploadedAt >= :fromDate)
          AND (:toDate IS NULL OR f.uploadedAt <= :toDate)
        """)
    Page<FileMetadata> searchFiles(
            @Param("owner") User owner,
            @Param("deleted") boolean deleted,
            @Param("query") String query,
            @Param("folderId") Long folderId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Pageable pageable
    );

    @Query("""
        SELECT f FROM FileMetadata f
        WHERE f.owner = :owner
          AND f.deleted = :deleted
          AND (:query IS NULL OR LOWER(f.originalFilename) LIKE LOWER(CONCAT('%', :query, '%')))
          AND (:folderId IS NULL OR (:folderId = -1L AND f.folder IS NULL) OR f.folder.id = :folderId)
          AND (:fromDate IS NULL OR f.uploadedAt >= :fromDate)
          AND (:toDate IS NULL OR f.uploadedAt <= :toDate)
        """)
    List<FileMetadata> searchAllFiles(
            @Param("owner") User owner,
            @Param("deleted") boolean deleted,
            @Param("query") String query,
            @Param("folderId") Long folderId,
            @Param("fromDate") LocalDateTime fromDate,
            @Param("toDate") LocalDateTime toDate,
            Sort sort
    );

    @Modifying
    @Query("UPDATE FileMetadata f SET f.downloadCount = f.downloadCount + 1 WHERE f.id = :id")
    int incrementDownloadCountById(@Param("id") Long id);

    @Query("""
        SELECT COALESCE(SUM(f.fileSize), 0) FROM FileMetadata f
        WHERE f.owner = :owner AND f.deleted = false
        """)
    long sumActiveStorageByOwner(@Param("owner") User owner);

    @Query("""
        SELECT COUNT(f) FROM FileMetadata f
        WHERE f.owner = :owner AND f.deleted = false
        """)
    long countActiveFilesByOwner(@Param("owner") User owner);

    @Query("""
        SELECT COALESCE(SUM(f.downloadCount), 0) FROM FileMetadata f
        WHERE f.owner = :owner AND f.deleted = false
        """)
    long sumDownloadsByOwner(@Param("owner") User owner);

    @Query("""
        SELECT COUNT(f) FROM FileMetadata f
        WHERE f.owner = :owner AND f.deleted = true
        """)
    long countTrashFilesByOwner(@Param("owner") User owner);

    List<FileMetadata> findTop5ByOwnerAndDeletedFalseOrderByDownloadCountDesc(User owner);

    List<FileMetadata> findTop5ByOwnerAndDeletedFalseOrderByUploadedAtDesc(User owner);

    @Query("""
        SELECT f.contentType, f.originalFilename, f.fileSize, f.uploadedAt
        FROM FileMetadata f
        WHERE f.owner = :owner AND f.deleted = false
        """)
    List<Object[]> findStorageProjectionByOwner(@Param("owner") User owner);
}
