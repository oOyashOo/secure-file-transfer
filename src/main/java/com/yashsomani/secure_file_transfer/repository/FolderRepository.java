package com.yashsomani.secure_file_transfer.repository;

import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.entity.Folder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FolderRepository extends JpaRepository<Folder, Long> {

    List<Folder> findByOwnerOrderByNameAsc(User owner);

    List<Folder> findByOwnerAndParentIsNullOrderByNameAsc(User owner);

    List<Folder> findByOwnerAndParentOrderByNameAsc(User owner, Folder parent);

    Optional<Folder> findByIdAndOwner(Long id, User owner);

    boolean existsByOwnerAndParentAndNameIgnoreCase(User owner, Folder parent, String name);

    boolean existsByOwnerAndParentIsNullAndNameIgnoreCase(User owner, String name);
}
