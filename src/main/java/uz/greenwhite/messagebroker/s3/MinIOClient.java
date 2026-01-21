package uz.greenwhite.messagebroker.s3;

import io.minio.*;
import io.minio.http.HttpUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;
import javax.annotation.concurrent.Immutable;

@Slf4j
@Configuration
@Immutable
@Lazy(value = false)
public class MinIOClient {
    private boolean isInitialized = false;
    private MinioAsyncClient client;
    private String bucketName;

    public MinIOClient(@Value("${s3.minio.url}") String endpoint,
                       @Value("${s3.minio.access-key}") String accessKey,
                       @Value("${s3.minio.secret-key}") String secretKey,
                       @Value("${s3.minio.bucket-name}") String bucketName) {
        try {
            long DEFAULT_CONNECTION_TIMEOUT = TimeUnit.MINUTES.toMillis(5);

            client = MinioAsyncClient.builder()
                    .endpoint(endpoint)
                    .credentials(accessKey, secretKey)
                    .httpClient(HttpUtils.disableCertCheck(HttpUtils.newDefaultHttpClient(DEFAULT_CONNECTION_TIMEOUT, DEFAULT_CONNECTION_TIMEOUT, DEFAULT_CONNECTION_TIMEOUT)))
                    .build();

            if (!checkBucketExist(bucketName)) throw new RuntimeException("Bucket not exist");

            this.bucketName = bucketName;
            this.isInitialized = true;
            log.info("MinIO client initialized successfully");
        } catch (Exception ex) {
            log.warn("Failed to initialize MinIO client. Error message: {}", ex.getMessage());
            this.client = null;
            this.bucketName = null;
        }
    }

    private boolean checkBucketExist(String bucketName) {
        try {
            return client.bucketExists(BucketExistsArgs.builder().bucket(bucketName).build()).get();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isInitialized() {
        return isInitialized;
    }

    private void checkInitialized() {
        if (!isInitialized()) throw new RuntimeException("S3Client not initialized");
    }

    public boolean checkObjectExist(String sha) {
        try {
            return client.statObject(StatObjectArgs.builder()
                    .bucket(bucketName)
                    .object(sha)
                    .build()).get() != null;
        } catch (Exception e) {
            return false;
        }
    }

    public void uploadObject(InputStream stream, String sha, String contentType, long fileSize) {
        checkInitialized();
        try {
            if (!checkObjectExist(sha)) {
                client.putObject(PutObjectArgs.builder()
                        .bucket(bucketName)
                        .object(sha)
                        .stream(stream, fileSize, -1)
                        .contentType(contentType)
                        .build()).get();
            }
        } catch (Exception e) {
            log.warn("Error while uploading file. SHA: {}, Error message: {}", sha, e.getMessage());
            throw new RuntimeException("Error while uploading file to S3", e);
        }
    }
}