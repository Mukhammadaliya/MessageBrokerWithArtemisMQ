package uz.greenwhite.messagebroker.model.api.v1.request;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import uz.greenwhite.messagebroker.util.StringToMapDeserializer;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Request {
    @JsonProperty("company_id")
    private String companyId;
    @JsonProperty("request_id")
    private String requestId;
    @JsonProperty("sync_id")
    private String syncId;
    @JsonProperty("base_url")
    private String baseUrl;
    @JsonProperty("uri")
    private String uri;
    @JsonProperty("params")
    private String params;
    @JsonProperty("method")
    private String method;
    @JsonProperty("destination")
    private RequestDestination destination;
    @JsonProperty("oauth2_provider")
    private String oAuth2Provider;
    @JsonProperty("headers")
    @JsonDeserialize(using = StringToMapDeserializer.class)
    private Map<String, String> headers;
    @JsonProperty("body")
    private String body;
}