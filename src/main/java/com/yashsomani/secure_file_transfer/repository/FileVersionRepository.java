package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.entity.FileVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FileVersionRepository extends JpaRepository<FileVersion, Long> {

    List<FileVersion> findByFileOrderByVersionNumberDesc(FileMetadata file);

    Optional<FileVersion> findByIdAndFile(Long id, FileMetadata file);

    void deleteByFile(FileMetadata file);
}
