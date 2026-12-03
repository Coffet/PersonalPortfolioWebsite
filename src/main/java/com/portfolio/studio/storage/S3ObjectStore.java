package com.portfolio.studio.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;

import org.springframework.util.StringUtils;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * {@link ObjectStore} implementation backed by an S3-compatible bucket via AWS SDK v2.
 */
public class S3ObjectStore implements ObjectStore {

    private final S3Client s3Client;
    private final String bucket;
    private final String keyPrefix;

    public S3ObjectStore(S3Client s3Client, String bucket) {
        this(s3Client, bucket, "");
    }

    public S3ObjectStore(S3Client s3Client, String bucket, String keyPrefix) {
        this.s3Client = s3Client;
        this.bucket = bucket;
        this.keyPrefix = S3StorageSupport.normalizeKeyPrefix(keyPrefix);
    }

    @Override
    public void put(String key, InputStream content, long contentLength, String contentType) throws IOException {
        String valid = ObjectKeyValidator.requireValid(key);
        String type = StringUtils.hasText(contentType) ? contentType : ContentTypeResolver.fromKey(valid);
        try {
            PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(fullKey(valid))
                .contentType(type)
                .contentLength(contentLength)
                .build();
            s3Client.putObject(request, RequestBody.fromInputStream(content, contentLength));
        } catch (SdkException exception) {
            throw wrap("Unable to store object in S3.", exception);
        }
    }

    @Override
    public Optional<StoredObject> get(String key) throws IOException {
        String valid = ObjectKeyValidator.requireValid(key);
        try {
            ResponseInputStream<GetObjectResponse> response = s3Client.getObject(
                GetObjectRequest.builder().bucket(bucket).key(fullKey(valid)).build()
            );
            GetObjectResponse metadata = response.response();
            long length = metadata.contentLength() != null ? metadata.contentLength() : -1L;
            String contentType = StringUtils.hasText(metadata.contentType())
                ? metadata.contentType()
                : ContentTypeResolver.fromKey(valid);
            return Optional.of(new StoredObject(response, length, contentType));
        } catch (NoSuchKeyException exception) {
            return Optional.empty();
        } catch (S3Exception exception) {
            if (isMissingObject(exception)) {
                return Optional.empty();
            }
            throw wrap("Unable to read object from S3.", exception);
        } catch (SdkException exception) {
            throw wrap("Unable to read object from S3.", exception);
        }
    }

    @Override
    public boolean exists(String key) throws IOException {
        String valid = ObjectKeyValidator.requireValid(key);
        try {
            s3Client.headObject(HeadObjectRequest.builder().bucket(bucket).key(fullKey(valid)).build());
            return true;
        } catch (NoSuchKeyException exception) {
            return false;
        } catch (S3Exception exception) {
            if (isMissingObject(exception)) {
                return false;
            }
            throw wrap("Unable to check object in S3.", exception);
        } catch (SdkException exception) {
            throw wrap("Unable to check object in S3.", exception);
        }
    }

    @Override
    public void deleteIfPresent(String key) throws IOException {
        Optional<String> parsed = ObjectKeyValidator.parse(key);
        if (parsed.isEmpty()) {
            return;
        }
        try {
            s3Client.deleteObject(
                DeleteObjectRequest.builder().bucket(bucket).key(fullKey(parsed.get())).build()
            );
        } catch (SdkException exception) {
            throw wrap("Unable to delete object from S3.", exception);
        }
    }

    /**
     * Verifies that the remote object exists and its bytes match the given local file using SHA-256.
     *
     * @param key       the relative object key
     * @param localFile the local file path to compare against
     * @return {@code true} if the remote object exists and has identical SHA-256 digest, {@code false} otherwise
     * @throws IOException if reading either the remote object or local file fails
     */
    public boolean hasMatchingContent(String key, Path localFile) throws IOException {
        if (localFile == null || !Files.isRegularFile(localFile)) {
            return false;
        }
        Optional<StoredObject> stored = get(key);
        if (stored.isEmpty()) {
            return false;
        }
        StoredObject remote = stored.get();
        try (InputStream remoteStream = remote.content()) {
            if (remote.contentLength() >= 0 && remote.contentLength() != Files.size(localFile)) {
                return false;
            }
            byte[] remoteHash = sha256(remoteStream);
            try (InputStream localStream = Files.newInputStream(localFile)) {
                byte[] localHash = sha256(localStream);
                return MessageDigest.isEqual(remoteHash, localHash);
            }
        }
    }

    String fullKey(String validKey) {
        return keyPrefix.isEmpty() ? validKey : keyPrefix + "/" + validKey;
    }

    private static boolean isMissingObject(S3Exception exception) {
        if (exception.statusCode() == 404) {
            return true;
        }
        String code = exception.awsErrorDetails() != null ? exception.awsErrorDetails().errorCode() : null;
        return "NoSuchKey".equalsIgnoreCase(code) || "NotFound".equalsIgnoreCase(code);
    }

    private static byte[] sha256(InputStream stream) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return digest.digest();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", exception);
        }
    }

    private static IOException wrap(String message, Exception exception) {
        return new IOException(message + " " + exception.getMessage(), exception);
    }
}
