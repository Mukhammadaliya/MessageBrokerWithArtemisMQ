package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import lombok.Data;
import lombok.Builder;

import java.util.Map;
import java.util.List;
import java.io.Serializable;

@Data
@Builder
public class MediaUploadMessage implements Serializable {
    private String id;
    private String requestURI;
    private Map<String, String[]> parameters;
    private Map<String, String> headers;
    private Map<String, FileData> formData;

    private List<File> files;
    private String params;
}