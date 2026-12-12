package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.service.FileService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/files")
public class FileDeleteController {

    private final FileService fileService;

    public FileDeleteController(FileService fileService) {
        this.fileService = fileService;
    }

    @DeleteMapping("/{fileId}")
    public ResponseEntity<?> deleteFile(
        @PathVariable Long fileId,
        @RequestParam(defaultValue = "false") boolean permanent,
        Authentication authentication) throws Exception {

        try {
            fileService.deleteMyFile(
                    fileId,
                    authentication.getName(),
                    permanent
            );

            return ResponseEntity.ok(
                    permanent ? "File permanently deleted." : "File moved to Trash."
            );

        } catch (IllegalArgumentException e) {
            if (e.getMessage() != null && e.getMessage().contains("active shares")) {
                return ResponseEntity.badRequest().body(e.getMessage());
            }
            return ResponseEntity.notFound().build();
        }
    }
}
