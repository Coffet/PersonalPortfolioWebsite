package com.portfolio.studio.config;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;

import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

import com.portfolio.studio.storage.LocalDiskObjectStore;
import com.portfolio.studio.storage.S3BucketSupport;
import com.portfolio.studio.storage.S3FullyConfiguredCondition;
import com.portfolio.studio.storage.S3ObjectStore;
import com.portfolio.studio.storage.S3StorageSupport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

/**
 * Configures the local-disk object store and, when opted in, an S3-compatible object store.
 */
@Configuration
public class StorageConfig {

    private static final Logger log = LoggerFactory.getLogger(StorageConfig.class);

    @Bean
    LocalDiskObjectStore localDiskObjectStore(PortfolioProperties portfolioProperties) {
        return new LocalDiskObjectStore(
            Paths.get(portfolioProperties.getStorage().getUploadRoot()).toAbsolutePath().normalize()
        );
    }

    @Bean(destroyMethod = "close")
    @Conditional(S3FullyConfiguredCondition.class)
    S3Client s3Client(PortfolioProperties portfolioProperties) {
        PortfolioProperties.Storage.S3 s3 = portfolioProperties.getStorage().getS3();
        String region = StringUtils.hasText(s3.getRegion()) ? s3.getRegion().trim() : "us-east-1";

        UrlConnectionHttpClient.Builder httpBuilder = UrlConnectionHttpClient.builder()
            .connectionTimeout(Duration.ofSeconds(10))
            .socketTimeout(Duration.ofSeconds(60));
        if (StringUtils.hasText(s3.getTrustCert())) {
            TrustManager[] trustManagers = loadTrustManagers(Paths.get(s3.getTrustCert().trim()));
            httpBuilder.tlsTrustManagersProvider(() -> trustManagers);
        }
        SdkHttpClient httpClient = httpBuilder.build();

        S3ClientBuilder builder = S3Client.builder()
            .httpClient(httpClient)
            .region(Region.of(region))
            .credentialsProvider(StaticCredentialsProvider.create(
                AwsBasicCredentials.create(s3.getAccessKey(), s3.getSecretKey())
            ))
            .serviceConfiguration(S3Configuration.builder()
                .pathStyleAccessEnabled(s3.isPathStyleAccess())
                .build());

        if (StringUtils.hasText(s3.getEndpoint())) {
            builder.endpointOverride(S3StorageSupport.requireAllowedEndpoint(s3.getEndpoint()));
        }

        S3Client client = builder.build();
        S3BucketSupport.ensureBucket(client, s3.getBucket().trim(), s3.isAutoCreateBucket());
        return client;
    }

    @Bean
    @Conditional(S3FullyConfiguredCondition.class)
    S3ObjectStore s3ObjectStore(S3Client s3Client, PortfolioProperties portfolioProperties) {
        PortfolioProperties.Storage.S3 s3 = portfolioProperties.getStorage().getS3();
        String bucket = s3.getBucket().trim();
        String keyPrefix = S3StorageSupport.normalizeKeyPrefix(s3.getKeyPrefix());
        log.info(
            "S3-compatible object store enabled for bucket '{}'{}",
            bucket,
            keyPrefix.isEmpty() ? "" : " (prefix '" + keyPrefix + "')"
        );
        return new S3ObjectStore(s3Client, bucket, keyPrefix);
    }

    private static TrustManager[] loadTrustManagers(Path certPath) {
        if (!Files.isRegularFile(certPath)) {
            throw new IllegalStateException(
                "portfolio.storage.s3.trust-cert is set but the file is missing."
            );
        }
        try (InputStream inputStream = Files.newInputStream(certPath)) {
            Certificate certificate = CertificateFactory.getInstance("X.509").generateCertificate(inputStream);
            KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
            keyStore.load(null, null);
            keyStore.setCertificateEntry("s3-endpoint", certificate);
            TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(
                TrustManagerFactory.getDefaultAlgorithm()
            );
            trustManagerFactory.init(keyStore);
            return trustManagerFactory.getTrustManagers();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to load portfolio.storage.s3.trust-cert.", exception);
        }
    }
}
