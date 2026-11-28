package com.lifeos.files;

import java.io.InputStream;

/**
 * Abstraction over application-managed object storage (MinIO in dev, S3-compatible in prod).
 */
public interface StorageService {

    void putObject(String key, InputStream content, long contentLength, String contentType);

    InputStream openObject(String key);

    void deleteObject(String key);

    boolean isHealthy();
}
