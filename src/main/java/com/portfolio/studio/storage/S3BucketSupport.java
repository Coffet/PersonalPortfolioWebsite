package com.portfolio.studio.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Startup bucket verification and optional creation helper for S3-compatible stores.
 */
public final class S3BucketSupport {

    private static final Logger log = LoggerFactory.getLogger(S3BucketSupport.class);

    private S3BucketSupport() {
    }

    /**
     * Verifies that the configured bucket exists, optionally creating it when absent.
     *
     * <p>Connectivity or permission errors do not abort application startup so the site
     * keeps running with local-disk fallback.</p>
     *
     * @param client           the configured S3 client
     * @param bucket           the target bucket name
     * @param autoCreateBucket whether to attempt creating the bucket when missing (HTTP 404)
     * @return {@code true} if the bucket exists or was created, {@code false} otherwise
     */
    public static boolean ensureBucket(S3Client client, String bucket, boolean autoCreateBucket) {
        if (!StringUtils.hasText(bucket)) {
            return false;
        }
        String name = bucket.trim();
        try {
            client.headBucket(HeadBucketRequest.builder().bucket(name).build());
            return true;
        } catch (NoSuchBucketException exception) {
            return createIfAllowed(client, name, autoCreateBucket, exception);
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                return createIfAllowed(client, name, autoCreateBucket, exception);
            }
            log.warn(
                "S3 storage is configured but bucket '{}' could not be verified (HTTP {}); continuing with local disk fallback.",
                name,
                exception.statusCode(),
                exception
            );
            return false;
        } catch (Exception exception) {
            log.warn(
                "S3 storage is configured but unreachable for bucket '{}'; continuing with local disk uploads.",
                name,
                exception
            );
            return false;
        }
    }

    private static boolean createIfAllowed(
        S3Client client,
        String bucket,
        boolean autoCreateBucket,
        Exception missingCause
    ) {
        if (!autoCreateBucket) {
            log.warn(
                "S3 bucket '{}' does not exist and auto-create-bucket is disabled; continuing with local disk fallback.",
                bucket,
                missingCause
            );
            return false;
        }
        try {
            client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
            log.info("Created S3 bucket '{}'.", bucket);
            return true;
        } catch (Exception exception) {
            log.warn(
                "S3 bucket '{}' could not be created; continuing with local disk fallback.",
                bucket,
                exception
            );
            return false;
        }
    }
}
