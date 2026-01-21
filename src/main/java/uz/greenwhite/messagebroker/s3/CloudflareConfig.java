package uz.greenwhite.messagebroker.s3;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;

import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;

@Slf4j
@Configuration
@ConfigurationProperties(prefix = "s3.cloudflare")
@Data
@Lazy(value = false)
public class CloudflareConfig {
    private String url;
    private String accessKey;
    private String secretKey;
    private Integer linkExpireTime;
    private Map<String, BucketInfo> buckets;
    private Boolean enableUpload;
    private Set<String> tempFileUploadUris;

    @PostConstruct
    private void init() {
        if (url == null || url.isEmpty()) {
            log.warn("Cloudflare S3 URL not found");
        }

        if (accessKey == null || accessKey.isEmpty()) {
            log.warn("Cloudflare S3 access key not found");
        }

        if (secretKey == null || secretKey.isEmpty()) {
            log.warn("Cloudflare S3 secret key not found");
        }

        if (linkExpireTime == null) {
            linkExpireTime = 24;
        }
        if (enableUpload == null) {
            enableUpload = true;
        }

        if (buckets == null || buckets.isEmpty()) {
            log.warn("Cloudflare S3 buckets not found");
        } else {
            Map<String, BucketInfo> temp = new HashMap<>(buckets.size());
            buckets.forEach((k, bucketInfo) -> temp.put(k.toUpperCase(), bucketInfo));

            buckets = temp;
        }

        if (tempFileUploadUris == null || tempFileUploadUris.isEmpty()) {
            log.warn("Cloudflare S3 tempFileUploadUris not found");
            tempFileUploadUris = new HashSet<>();
        }
    }

    public BucketInfo getBucketInfo(Bucket bucket) {
        return buckets.get(bucket.name());
    }

    public boolean isUploadEnabled() {
        return enableUpload;
    }

    public boolean isTempUri(String uri) {
        return tempFileUploadUris.contains(uri);
    }
}