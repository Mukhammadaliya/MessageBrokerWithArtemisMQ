package uz.greenwhite.messagebroker.model.api.v1.request;

import lombok.Data;
import lombok.Builder;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@Builder
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RequestResponse<T> {
    @JsonProperty("status")
    private int status;
    @JsonProperty("content_type")
    private String contentType;
    @JsonProperty("body")
    private T body;
}
