package uz.greenwhite.messagebroker.s3;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.auth.signer.AwsS3V4Signer;
import software.amazon.awssdk.core.client.config.SdkAdvancedClientOption;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.*;

import javax.annotation.concurrent.Immutable;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;

@Slf4j
@Configuration
@Immutable
@Lazy(value = false)
public class CloudflareR2Client {
    private S3Client client;
    private final CloudflareConfig config;
    private boolean isInitialized;

    public CloudflareR2Client(CloudflareConfig config) {
        this.config = config;

        try {
            client = buildS3Client(config);

            for (Bucket bucket : Bucket.values()) {
                BucketInfo bucketInfo = config.getBucketInfo(bucket);
                if (bucketInfo == null || bucketInfo.name() == null || bucketInfo.name().isEmpty()) {
                    throw new RuntimeException("Bucket name not found for " + bucket.name());
                } else if (!checkBucketExist(bucketInfo.name())) {
                    throw new RuntimeException("Bucket " + bucketInfo.name() + " not exists");
                }
            }

            this.isInitialized = true;
            log.info("CloudFlareR2 client initialized successfully");
        } catch (Exception ex) {
            log.warn("Failed to initialize CloudFlareR2 client. Error message: {}", ex.getMessage());
            this.client = null;
            this.isInitialized = false;
        }
    }

    private static S3Client buildS3Client(CloudflareConfig config) {
        AwsBasicCredentials credentials = AwsBasicCredentials.create(
                config.getAccessKey(),
                config.getSecretKey()
        );

        S3Configuration serviceConfiguration = S3Configuration.builder()
                .pathStyleAccessEnabled(true)
                .build();

        return S3Client.builder()
                .endpointOverride(URI.create(config.getUrl()))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .region(Region.of("auto"))
                .serviceConfiguration(serviceConfiguration)
                .overrideConfiguration(clientOverrideConfiguration ->
                        clientOverrideConfiguration.putAdvancedOption(SdkAdvancedClientOption.SIGNER,
                                        AwsS3V4Signer.create()).apiCallTimeout(Duration.ofMinutes(5))
                                .apiCallAttemptTimeout(Duration.ofMinutes(5)))
                .build();
    }

    private boolean checkBucketExist(String bucketName) {
        try {
            return client.headBucket(builder -> builder.bucket(bucketName)).sdkHttpResponse().isSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isInitialized() {
        return isInitialized;
    }

    private void checkInitialized() {
        if (!isInitialized()) throw new RuntimeException("CloudflareR2 client  not initialized");
    }

    public S3Client getClient() {
        checkInitialized();
        return client;
    }

    private String getObjectPath(String sha) {
        return sha.substring(0, 2) + "/" + sha.substring(2, 4) + "/" + sha;
    }

    public boolean checkObjectExist(Bucket bucket, String sha) {
        try {
            HeadObjectResponse headObjectResponse = client.headObject(builder -> builder.bucket(config.getBucketInfo(bucket).name()).key(getObjectPath(sha)));

            return headObjectResponse.sdkHttpResponse().isSuccessful() && headObjectResponse.contentLength() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public void uploadObject(Bucket bucket, InputStream stream, String sha, String contentType, long fileSize) {
        checkInitialized();
        try {
            if (!checkObjectExist(bucket, sha)) {

                client.putObject(PutObjectRequest.builder()
                        .bucket(config.getBucketInfo(bucket).name())
                        .key(getObjectPath(sha))
                        .contentType(contentType)
                        .build(), RequestBody.fromInputStream(stream, fileSize));
            }
        } catch (Exception e) {
            log.warn("Error while uploading file. Bucket: {}, SHA: {}, Error message: {}", bucket.name(), sha, e.getMessage());
            throw new RuntimeException("Error while uploading file to CloudflareR2", e);
        }
    }
}