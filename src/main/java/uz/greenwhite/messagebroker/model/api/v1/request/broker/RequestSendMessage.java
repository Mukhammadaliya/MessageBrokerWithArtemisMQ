package uz.greenwhite.messagebroker.model.api.v1.request.broker;

import lombok.Data;
import lombok.Builder;

import uz.greenwhite.messagebroker.model.api.v1.request.RequestDestination;

import java.util.Map;
import java.io.Serializable;

@Data
@Builder
public class RequestSendMessage implements Serializable {
    private String id;
    private String baseUrl;
    private String uri;
    private String params;
    private String method;
    private RequestDestination destination;
    private String oAuth2Provider;
    private Map<String, String> headers;
    private String body;
}