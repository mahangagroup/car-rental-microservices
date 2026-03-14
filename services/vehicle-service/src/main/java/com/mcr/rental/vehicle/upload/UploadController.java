package com.mcr.rental.vehicle.upload;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/uploads")
public class UploadController {

  private final S3PresignService presign;

  public UploadController(S3PresignService presign) { this.presign = presign; }

  @PostMapping("/presign")
  public ResponseEntity<?> presign(@RequestBody PresignRequest req) {
    // req.name, req.contentType
    String key = "vehicles/" + java.util.UUID.randomUUID() + "-" + req.name.replaceAll("[^a-zA-Z0-9._-]", "_");
    var r = presign.presignPut(key, req.contentType, Duration.ofMinutes(15));
    return ResponseEntity.ok(Map.of("uploadUrl", r.uploadUrl(), "publicUrl", r.publicUrl(), "key", r.key()));
  }

  public static class PresignRequest {
    public String name;
    public String contentType;
  }
}
