package com.yashsomani.secure_file_transfer.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ObjectStorageConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(ObjectStorageConfiguration.class);

    @Bean
    public EncryptedObjectStorage encryptedObjectStorage(
            @Value("${app.storage.s3.enabled:false}") boolean s3Enabled,
            @Value("${app.storage.s3.endpoint:}") String endpoint,
            @Value("${app.storage.s3.bucket:}") String bucket,
            @Value("${app.storage.s3.region:auto}") String region,
            @Value("${app.storage.s3.access-key:}") String accessKey,
            @Value("${app.storage.s3.secret-key:}") String secretKey,
            @Value("${app.storage.s3.key-prefix:encrypted-uploads/}") String keyPrefix) {

        if (s3Enabled) {
            logger.info("Encrypted object storage configured: S3-compatible bucket={} endpoint={}", bucket, endpoint);
            return new S3CompatibleObjectStorage(endpoint, bucket, region, accessKey, secretKey, keyPrefix);
        }
        logger.info("Encrypted object storage configured: local filesystem (encrypted-uploads/)");
        return new LocalFileSystemObjectStorage();
    }
}
