package com.yashsomani.secure_file_transfer.controller;

import com.yashsomani.secure_file_transfer.FileMetadata;
import com.yashsomani.secure_file_transfer.dto.FileMetadataResponse;
import com.yashsomani.secure_file_transfer.service.FileService;
import com.yashsomani.secure_file_transfer.service.FileValidationService;
import com.yashsomani.secure_file_transfer.service.MalwareScanService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class UploadController {

    private final FileService fileService;
    private final FileValidationService validationService;
    private final MalwareScanService malwareScanService;

    public UploadController(
            FileService fileService,
            FileValidationService validationService,
            MalwareScanService malwareScanService) {
        this.fileService = fileService;
        this.validationService = validationService;
        this.malwareScanService = malwareScanService;
    }

    @PostMapping("/api/upload")
    public ResponseEntity<String> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long folderId,
            Authentication authentication) {

        try {
            validationService.validateUpload(file);
            try (var in = file.getInputStream()) {
                malwareScanService.scanInputStream(in);
            }

            FileMetadata metadata = fileService.uploadFile(
                    file,
                    authentication.getName(),
                    folderId
            );

            return ResponseEntity.ok(
                    "File encrypted and saved successfully! " +
                    "Encrypted filename: " +
                    metadata.getEncryptedFilename()
            );

        } catch (FileValidationService.FileValidationException e) {
            return ResponseEntity.badRequest()
                    .body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("File upload failed");
        }
    }

    @PostMapping("/api/upload/batch")
    public ResponseEntity<Map<String, Object>> uploadBatch(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(required = false) Long folderId,
            Authentication authentication) throws Exception {

        List<FileMetadataResponse> uploaded = new java.util.ArrayList<>();
        for (MultipartFile file : files) {
            validationService.validateUpload(file);
            try (var in = file.getInputStream()) {
                malwareScanService.scanInputStream(in);
            }
            FileMetadata metadata = fileService.uploadFile(file, authentication.getName(), folderId);
            uploaded.add(FileMetadataResponse.from(metadata));
        }

        return ResponseEntity.ok(Map.of(
                "uploadedCount", uploaded.size(),
                "files", uploaded
        ));
    }
}
