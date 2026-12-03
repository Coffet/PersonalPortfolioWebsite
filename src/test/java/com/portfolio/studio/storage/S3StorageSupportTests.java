package com.portfolio.studio.storage;

import com.portfolio.studio.config.PortfolioProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class S3StorageSupportTests {

    @Test
    void requiresHttpsEndpointWhenValidated() {
        assertThat(S3StorageSupport.requireAllowedEndpoint("https://127.0.0.1:9000").toString())
            .isEqualTo("https://127.0.0.1:9000");

        assertThatThrownBy(() -> S3StorageSupport.requireAllowedEndpoint("http://127.0.0.1:9000"))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("HTTPS");

        assertThatThrownBy(() -> S3StorageSupport.requireAllowedEndpoint("not-a-url"))
            .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void supportsBothEndpointBasedAndAwsRegionBasedConfigs() {
        PortfolioProperties.Storage.S3 s3 = new PortfolioProperties.Storage.S3();
        s3.setEnabled(true);
        s3.setAccessKey("key");
        s3.setSecretKey("secret");
        s3.setBucket("portfolio-uploads");
        s3.setRegion("ap-southeast-1");

        assertThat(S3StorageSupport.isFullyConfigured(s3)).isTrue();

        s3.setRegion("");
        assertThat(S3StorageSupport.isFullyConfigured(s3)).isFalse();

        s3.setEndpoint("https://127.0.0.1:9000");
        assertThat(S3StorageSupport.isFullyConfigured(s3)).isTrue();

        s3.setEnabled(false);
        assertThat(S3StorageSupport.isFullyConfigured(s3)).isFalse();
    }

    @Test
    void normalizesOptionalKeyPrefix() {
        assertThat(S3StorageSupport.normalizeKeyPrefix("")).isEmpty();
        assertThat(S3StorageSupport.normalizeKeyPrefix("///")).isEmpty();
        assertThat(S3StorageSupport.normalizeKeyPrefix("/site/media/")).isEqualTo("site/media");
        assertThatThrownBy(() -> S3StorageSupport.normalizeKeyPrefix("bad/../prefix"))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
