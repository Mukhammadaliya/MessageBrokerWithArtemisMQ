package uz.greenwhite.messagebroker.model.api.v1.request.broker;

import lombok.Data;
import lombok.Builder;

@Builder
@Data
public class ResponseLoadMessage {
    private String id;
    private String baseUrl;
    private String statusUri;
}
