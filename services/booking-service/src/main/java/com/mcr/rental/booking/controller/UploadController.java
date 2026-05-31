package com.mcr.rental.booking.controller;

import com.mcr.rental.booking.service.S3UploadService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * Generic file upload endpoint for evidence photos, DL images, etc.
 * POST /api/uploads/evidence  — upload a single file, returns S3 URL
 */
@RestController
@RequestMapping("/api/uploads")
public class UploadController {

    private final S3UploadService s3;

    public UploadController(S3UploadService s3) {
        this.s3 = s3;
    }

    @PostMapping(value = "/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadEvidence(
            @RequestPart("file") MultipartFile file) {
        try {
            String url = s3.upload(file, "evidence");
            return ResponseEntity.ok(Map.of("url", url));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "Upload failed: " + e.getMessage()));
        }
    }
}
