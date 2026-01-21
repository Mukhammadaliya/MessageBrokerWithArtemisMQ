package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import lombok.Data;
import lombok.Builder;

import java.util.Map;
import java.io.Serializable;

@Data
@Builder
public class SimpleMessage implements Serializable {
    private String id;
    private String requestMethod;
    private String requestURI;
    private Map<String, String[]> parameters;
    private Map<String, String> headers;
    private byte[] body;

    private File file;
}