package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.service.ChunkUploadService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api/upload/chunk")
public class ChunkUploadController {

    private final ChunkUploadService chunkUploadService;

    public ChunkUploadController(ChunkUploadService chunkUploadService) {
        this.chunkUploadService = chunkUploadService;
    }

    @PostMapping("/init")
    public ResponseEntity<Map<String, Object>> initChunkUpload(
            @RequestParam String filename,
            @RequestParam(required = false) String contentType,
            @RequestParam long totalSize,
            @RequestParam int totalChunks,
            @RequestParam(required = false) Long folderId,
            Authentication authentication) throws Exception {
        return ResponseEntity.ok(chunkUploadService.initSession(
                authentication.getName(), filename, contentType, totalSize, totalChunks, folderId));
    }

    @PostMapping("/{uploadId}")
    public ResponseEntity<Map<String, Object>> uploadChunk(
            @PathVariable String uploadId,
            @RequestParam int chunkIndex,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) throws Exception {
        return ResponseEntity.ok(chunkUploadService.uploadChunk(
                authentication.getName(), uploadId, chunkIndex, file));
    }

    @GetMapping("/{uploadId}/status")
    public ResponseEntity<Map<String, Object>> getChunkStatus(
            @PathVariable String uploadId,
            Authentication authentication) throws Exception {
        return ResponseEntity.ok(chunkUploadService.getSessionStatus(authentication.getName(), uploadId));
    }

    @PostMapping("/{uploadId}/complete")
    public ResponseEntity<FileMetadataResponse> completeChunkUpload(
            @PathVariable String uploadId,
            Authentication authentication) throws Exception {
        return ResponseEntity.ok(chunkUploadService.completeUpload(authentication.getName(), uploadId));
    }
}
