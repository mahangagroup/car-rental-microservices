package com.mcr.rental.vehicle.upload;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.EnvironmentVariableCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;
import java.time.Duration;

@Service
public class S3PresignService {
  private final S3Presigner presigner;
  private final String bucket;
  private final String regionId;

  public S3PresignService(@Value("${aws.region}") String region,
                          @Value("${aws.s3.bucket}") String bucket,
                          @Value("${aws.s3.endpoint:}") String endpoint) {
    this.bucket = bucket;
    this.regionId = region;

    S3Presigner.Builder b = S3Presigner.builder()
      .region(Region.of(region))
      .credentialsProvider(EnvironmentVariableCredentialsProvider.create());

    if (endpoint != null && !endpoint.isBlank()) {
      b.endpointOverride(URI.create(endpoint));
    }

    this.presigner = b.build();
  }

  public PresignResult presignPut(String key, String contentType, Duration expiry) {
    PutObjectRequest por = PutObjectRequest.builder()
        .bucket(bucket)
        .key(key)
        .contentType(contentType)
        .acl("public-read") // optional — prefer bucket policy
        .build();

    PutObjectPresignRequest popr = PutObjectPresignRequest.builder()
        .putObjectRequest(por)
        .signatureDuration(expiry)
        .build();

    var presigned = presigner.presignPutObject(popr);
    String uploadUrl = presigned.url().toString();

    // Use the stored regionId instead of presigner.region()
    String publicUrl = String.format("https://%s.s3.%s.amazonaws.com/%s",
                                     bucket, regionId, key);

    return new PresignResult(uploadUrl, publicUrl, key);
  }

  public static record PresignResult(String uploadUrl, String publicUrl, String key) {}
}