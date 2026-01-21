package uz.greenwhite.messagebroker.model.api.v1.order.broker;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class OrderMessage {
    private String id;
    private String requestURI;
    private Map<String, String> headers;
    private byte[] body;
}
