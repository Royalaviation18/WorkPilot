package com.workpilot.document.storage;

/**
 * Abstraction over object storage (MinIO / S3) for storing and retrieving document binaries.
 */
public interface ObjectStorageClient {

    void upload(String bucket, String key, byte[] content, String contentType);

    byte[] download(String bucket, String key);

    void delete(String bucket, String key);
}
