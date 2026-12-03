package com.portfolio.studio.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.portfolio.studio.config.PortfolioProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * One-shot startup runner for migrating local uploads to S3 and optionally cleaning up verified local copies.
 */
@Component
public class StorageMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(StorageMigrationRunner.class);

    private final PortfolioProperties portfolioProperties;
    private final LocalDiskObjectStore localDiskObjectStore;
    private final S3ObjectStore s3ObjectStore;

    public StorageMigrationRunner(
        PortfolioProperties portfolioProperties,
        LocalDiskObjectStore localDiskObjectStore,
        ObjectProvider<S3ObjectStore> s3ObjectStoreProvider
    ) {
        this.portfolioProperties = portfolioProperties;
        this.localDiskObjectStore = localDiskObjectStore;
        this.s3ObjectStore = s3ObjectStoreProvider.getIfAvailable();
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        PortfolioProperties.Storage.S3 s3 = portfolioProperties.getStorage().getS3();
        boolean migrate = s3.isMigrate();
        boolean deleteAfterVerify = s3.isDeleteLocalAfterVerify();
        if (!migrate && !deleteAfterVerify) {
            return;
        }
        if (s3ObjectStore == null) {
            throw new IllegalStateException(
                "portfolio.storage.s3.migrate or delete-local-after-verify is true, but S3 storage is not fully configured."
            );
        }
        if (migrate) {
            copyDiskToS3();
        }
        if (deleteAfterVerify) {
            deleteLocalCopiesPresentInS3();
        }
    }

    void copyDiskToS3() throws IOException {
        List<String> keys = localDiskObjectStore.listKeys();
        int copied = 0;
        int skipped = 0;
        for (String key : keys) {
            if (s3ObjectStore.exists(key)) {
                skipped++;
                continue;
            }
            Path filePath = localDiskObjectStore.getUploadRoot().resolve(key).normalize();
            try (InputStream inputStream = Files.newInputStream(filePath)) {
                s3ObjectStore.put(key, inputStream, Files.size(filePath), ContentTypeResolver.fromKey(key));
            }
            copied++;
        }
        log.info("S3 migrate copied {} object(s); skipped {} already present. Disk files were kept.", copied, skipped);
    }

    void deleteLocalCopiesPresentInS3() throws IOException {
        List<String> keys = localDiskObjectStore.listKeys();
        int deleted = 0;
        int kept = 0;
        for (String key : keys) {
            Path filePath = localDiskObjectStore.getUploadRoot().resolve(key).normalize();
            if (s3ObjectStore.hasMatchingContent(key, filePath)) {
                localDiskObjectStore.deleteIfPresent(key);
                deleted++;
            } else {
                kept++;
            }
        }
        log.info(
            "S3 delete-local-after-verify removed {} disk file(s); kept {} missing or not matching S3 content.",
            deleted,
            kept
        );
    }
}
