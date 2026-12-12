package com.yashsomani.secure_file_transfer.service;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.User;
import com.yashsomani.secure_file_transfer.dto.FolderResponse;
import com.yashsomani.secure_file_transfer.entity.Folder;
import com.yashsomani.secure_file_transfer.repository.FileRepository;
import com.yashsomani.secure_file_transfer.repository.FolderRepository;
import com.yashsomani.secure_file_transfer.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class FolderService {

    private final FolderRepository folderRepository;
    private final FileRepository fileRepository;
    private final UserRepository userRepository;
    private final SecurityLogService securityLogService;

    public FolderService(
            FolderRepository folderRepository,
            FileRepository fileRepository,
            UserRepository userRepository,
            SecurityLogService securityLogService) {
        this.folderRepository = folderRepository;
        this.fileRepository = fileRepository;
        this.userRepository = userRepository;
        this.securityLogService = securityLogService;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("authentication.name == #email")
    public List<FolderResponse> listFolders(String email, Long parentId) {
        User owner = getUser(email);
        List<Folder> folders;
        if (parentId == null) {
            folders = folderRepository.findByOwnerOrderByNameAsc(owner);
        } else if (parentId == -1L) {
            folders = folderRepository.findByOwnerAndParentIsNullOrderByNameAsc(owner);
        } else {
            Folder parent = folderRepository.findByIdAndOwner(parentId, owner)
                    .orElseThrow(() -> new NoSuchElementException("Parent folder not found."));
            folders = folderRepository.findByOwnerAndParentOrderByNameAsc(owner, parent);
        }
        return folders.stream().map(FolderResponse::from).toList();
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public FolderResponse createFolder(String email, String name, Long parentId) {
        User owner = getUser(email);
        String cleanName = sanitizeFolderName(name);

        Folder parent = null;
        if (parentId != null) {
            parent = folderRepository.findByIdAndOwner(parentId, owner)
                    .orElseThrow(() -> new NoSuchElementException("Parent folder not found."));
            if (folderRepository.existsByOwnerAndParentAndNameIgnoreCase(owner, parent, cleanName)) {
                throw new IllegalArgumentException("A folder with that name already exists here.");
            }
        } else if (folderRepository.existsByOwnerAndParentIsNullAndNameIgnoreCase(owner, cleanName)) {
            throw new IllegalArgumentException("A folder with that name already exists in root.");
        }

        Folder saved = folderRepository.save(new Folder(cleanName, owner, parent));
        securityLogService.logActivity(email, "FOLDER_CREATED", "Created folder \"" + cleanName + "\"", "SUCCESS");
        return FolderResponse.from(saved);
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public FolderResponse renameFolder(String email, Long folderId, String newName) {
        User owner = getUser(email);
        Folder folder = folderRepository.findByIdAndOwner(folderId, owner)
                .orElseThrow(() -> new NoSuchElementException("Folder not found."));
        String cleanName = sanitizeFolderName(newName);

        Folder parent = folder.getParent();
        boolean duplicate = parent == null
                ? folderRepository.existsByOwnerAndParentIsNullAndNameIgnoreCase(owner, cleanName)
                : folderRepository.existsByOwnerAndParentAndNameIgnoreCase(owner, parent, cleanName);
        if (duplicate && !folder.getName().equalsIgnoreCase(cleanName)) {
            throw new IllegalArgumentException("A folder with that name already exists here.");
        }

        folder.setName(cleanName);
        folderRepository.save(folder);
        return FolderResponse.from(folder);
    }

    @Transactional
    @PreAuthorize("authentication.name == #email")
    public void deleteFolder(String email, Long folderId) {
        User owner = getUser(email);
        Folder folder = folderRepository.findByIdAndOwner(folderId, owner)
                .orElseThrow(() -> new NoSuchElementException("Folder not found."));

        // Move files safely back to root instead of deleting user files
        List<FileMetadata> files = fileRepository.findByOwnerAndFolder(owner, folder);
        for (FileMetadata file : files) {
            file.setFolder(null);
        }
        fileRepository.saveAll(files);

        // Reparent child folders to deleted folder's parent
        List<Folder> children = folderRepository.findByOwnerAndParentOrderByNameAsc(owner, folder);
        for (Folder child : children) {
            child.setParent(folder.getParent());
        }
        folderRepository.saveAll(children);

        folderRepository.delete(folder);
        securityLogService.logActivity(email, "FOLDER_DELETED", "Deleted folder \"" + folder.getName() + "\"", "SUCCESS");
    }

    private String sanitizeFolderName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Folder name is required.");
        }
        String trimmed = name.trim();
        if (trimmed.length() > 120 || trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains("..")) {
            throw new IllegalArgumentException("Invalid folder name.");
        }
        return trimmed;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found."));
    }
}
