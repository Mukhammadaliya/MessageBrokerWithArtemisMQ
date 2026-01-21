package uz.greenwhite.messagebroker.model.api.v1.request.broker;

import lombok.Data;
import lombok.Builder;
import uz.greenwhite.messagebroker.model.api.v1.Response;

@Builder
@Data
public class ResponseSaveMessage {
    private String id;
    private Response response;
    private String errorMessage;
}
