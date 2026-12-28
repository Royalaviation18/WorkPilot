package com.workpilot.document.storage;

import com.workpilot.common.exception.ApiException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketAlreadyExistsException;
import software.amazon.awssdk.services.s3.model.BucketAlreadyOwnedByYouException;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * AWS SDK v2 implementation of {@link ObjectStorageClient} compatible with MinIO and Amazon S3.
 */
@Component
public class S3ObjectStorageClient implements ObjectStorageClient {

    private static final Logger log = LoggerFactory.getLogger(S3ObjectStorageClient.class);

    private final S3Client s3Client;
    private final Set<String> verifiedBuckets = ConcurrentHashMap.newKeySet();

    public S3ObjectStorageClient(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Override
    public void upload(String bucket, String key, byte[] content, String contentType) {
        try {
            ensureBucketExists(bucket);
            PutObjectRequest request = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType(contentType)
                    .contentLength((long) content.length)
                    .build();
            s3Client.putObject(request, RequestBody.fromBytes(content));
        } catch (SdkException ex) {
            log.error("Failed to upload object bucket={} key={}", bucket, key, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to store document in object storage");
        }
    }

    @Override
    public byte[] download(String bucket, String key) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            return s3Client.getObjectAsBytes(request).asByteArray();
        } catch (NoSuchKeyException | NoSuchBucketException ex) {
            throw ApiException.notFound("Stored document content not found");
        } catch (SdkException ex) {
            log.error("Failed to download object bucket={} key={}", bucket, key, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to retrieve document from object storage");
        }
    }

    @Override
    public void delete(String bucket, String key) {
        try {
            DeleteObjectRequest request = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            s3Client.deleteObject(request);
        } catch (SdkException ex) {
            log.error("Failed to delete object bucket={} key={}", bucket, key, ex);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Failed to delete document from object storage");
        }
    }

    private void ensureBucketExists(String bucket) {
        if (verifiedBuckets.contains(bucket)) {
            return;
        }
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
            verifiedBuckets.add(bucket);
        } catch (NoSuchBucketException ex) {
            try {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
                log.info("Created object storage bucket '{}'", bucket);
            } catch (BucketAlreadyOwnedByYouException | BucketAlreadyExistsException ignored) {
                // Created concurrently by another request or instance
            }
            verifiedBuckets.add(bucket);
        }
    }
}
