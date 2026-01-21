package uz.greenwhite.messagebroker.model.api.v1;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MessageInfo {
    private String id;
    private MessageStatus status;
    private String callbackUrl;
    private Response response;
    private String errorMessage;
    private long timestamp;
    private long updatedAt;
}
