package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.FolderResponse;
import com.yashsomani.secure_file_transfer.service.FolderService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/folders")
public class FolderController {

    private final FolderService folderService;

    public FolderController(FolderService folderService) {
        this.folderService = folderService;
    }

    @GetMapping
    public ResponseEntity<List<FolderResponse>> listFolders(
            @RequestParam(required = false) Long parentId,
            Authentication authentication) {
        return ResponseEntity.ok(folderService.listFolders(authentication.getName(), parentId));
    }

    @PostMapping
    public ResponseEntity<FolderResponse> createFolder(
            @RequestParam String name,
            @RequestParam(required = false) Long parentId,
            Authentication authentication) {
        return ResponseEntity.ok(folderService.createFolder(authentication.getName(), name, parentId));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<FolderResponse> renameFolder(
            @PathVariable Long id,
            @RequestParam String name,
            Authentication authentication) {
        return ResponseEntity.ok(folderService.renameFolder(authentication.getName(), id, name));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteFolder(
            @PathVariable Long id,
            Authentication authentication) {
        folderService.deleteFolder(authentication.getName(), id);
        return ResponseEntity.ok(Map.of("message", "Folder deleted. Contained files moved to root."));
    }
}
