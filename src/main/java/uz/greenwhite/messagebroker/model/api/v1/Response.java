package uz.greenwhite.messagebroker.model.api.v1;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Response {
    private int status;
    private String contentType;
    private byte[] body;
}
