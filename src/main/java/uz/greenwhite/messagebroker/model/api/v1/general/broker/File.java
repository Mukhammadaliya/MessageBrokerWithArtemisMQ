package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import lombok.Data;
import lombok.Builder;
import uz.greenwhite.messagebroker.s3.Bucket;

import java.util.Map;
import java.util.HashMap;
import java.io.Serializable;

@Data
@Builder
public class File implements Serializable {
    private String sha;
    private byte[] data;
    private String contentType;
    private String fileName;
    private String storeKind;
    private Bucket bucket;

    public Map<String, String> buildProperties() {
        Map<String, String> properties = new HashMap<>(6);
        properties.put("file_name", fileName);
        properties.put("content_type", contentType);
        properties.put("file_size", String.valueOf(data.length));
        properties.put("sha", sha);
        properties.put("store_kind", storeKind);
        properties.put("bucket", bucket == null ? "" : bucket.name());
        return properties;
    }
}
