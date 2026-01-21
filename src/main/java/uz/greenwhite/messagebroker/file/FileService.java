package uz.greenwhite.messagebroker.file;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.s3.Bucket;
import uz.greenwhite.messagebroker.s3.CloudflareConfig;
import uz.greenwhite.messagebroker.s3.CloudflareR2Client;
import uz.greenwhite.messagebroker.s3.MinIOClient;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;

import java.util.List;
import java.io.ByteArrayInputStream;

@Service
@RequiredArgsConstructor
public class FileService {
    private final MinIOClient minIOClient;
    private final CloudflareConfig cloudflareConfig;
    private final CloudflareR2Client cloudflareR2Client;

    public void uploadFiles(List<File> files) {
        files.forEach(this::uploadFile);
    }

    public void uploadFile(File file) {
        if (file.getBucket() == null) {
            minIOClient.uploadObject(new ByteArrayInputStream(file.getData()),
                    file.getSha(),
                    file.getContentType(),
                    file.getData().length);
        } else {
            cloudflareR2Client.uploadObject(file.getBucket(),
                    new ByteArrayInputStream(file.getData()),
                    file.getSha(),
                    file.getContentType(),
                    file.getData().length);
        }
    }

    public boolean isS3Initialized() {
        return minIOClient.isInitialized() || cloudflareR2Client.isInitialized();
    }

    public Bucket getBucket(String requestURI) {
        Bucket bucket = null;

        if (cloudflareR2Client.isInitialized() && cloudflareConfig.isUploadEnabled()) {
            bucket = cloudflareConfig.isTempUri(requestURI) ? Bucket.TEMP : Bucket.PERMANENT;
        }

        return bucket;
    }
}
