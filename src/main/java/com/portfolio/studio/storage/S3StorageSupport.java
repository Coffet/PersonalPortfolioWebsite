package com.portfolio.studio.storage;

import java.net.URI;

import com.portfolio.studio.config.PortfolioProperties;
import org.springframework.util.StringUtils;

/**
 * Validation and normalization helpers for S3-compatible object storage configuration.
 */
public final class S3StorageSupport {

    private S3StorageSupport() {
    }

    /**
     * Determines whether S3 storage is enabled and has all required configuration values.
     *
     * <p>Requires {@code bucket}, {@code accessKey}, {@code secretKey}, and either a custom
     * {@code endpoint} (for MinIO, Cloudflare R2, Backblaze B2, etc.) or a {@code region}
     * (for standard AWS S3).</p>
     *
     * @param s3 the S3 storage configuration
     * @return {@code true} if enabled and minimally configured, {@code false} otherwise
     */
    public static boolean isFullyConfigured(PortfolioProperties.Storage.S3 s3) {
        if (s3 == null || !s3.isEnabled()) {
            return false;
        }
        boolean hasTarget = StringUtils.hasText(s3.getEndpoint()) || StringUtils.hasText(s3.getRegion());
        return hasTarget
            && StringUtils.hasText(s3.getAccessKey())
            && StringUtils.hasText(s3.getSecretKey())
            && StringUtils.hasText(s3.getBucket());
    }

    /**
     * Validates and normalizes an S3 endpoint URL for use with configured credentials.
     *
     * @param rawEndpoint the endpoint URL to validate
     * @return the validated HTTPS endpoint URI
     * @throws IllegalStateException if the endpoint is blank, malformed, or does not use HTTPS
     */
    public static URI requireAllowedEndpoint(String rawEndpoint) {
        if (!StringUtils.hasText(rawEndpoint)) {
            throw new IllegalStateException(
                "portfolio.storage.s3.endpoint must be an absolute URL."
            );
        }
        URI endpoint;
        try {
            endpoint = URI.create(rawEndpoint.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                "portfolio.storage.s3.endpoint must be an absolute URL.",
                exception
            );
        }
        if (endpoint.getScheme() == null || endpoint.getHost() == null) {
            throw new IllegalStateException(
                "portfolio.storage.s3.endpoint must be an absolute URL."
            );
        }
        if ("https".equalsIgnoreCase(endpoint.getScheme())) {
            return endpoint;
        }
        throw new IllegalStateException(
            "portfolio.storage.s3.endpoint must use HTTPS when credentials are configured."
        );
    }

    /**
     * Normalizes an optional key prefix by stripping leading/trailing slashes and validating path segments.
     *
     * @param rawPrefix the raw configured key prefix
     * @return normalized prefix without leading or trailing slashes, or empty string if blank
     */
    public static String normalizeKeyPrefix(String rawPrefix) {
        if (!StringUtils.hasText(rawPrefix)) {
            return "";
        }
        String trimmed = rawPrefix.replace('\\', '/').trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            return "";
        }
        return ObjectKeyValidator.requireValid(trimmed);
    }
}
