package uz.greenwhite.messagebroker.model.api.v1.request;

import lombok.Data;
import lombok.Builder;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@Builder
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RequestResponseSave<T> {
    @JsonProperty("company_id")
    private String companyId;
    @JsonProperty("request_id")
    private String requestId;
    @JsonProperty("response")
    private RequestResponse<T> response;
    @JsonProperty("error_message")
    private String errorMessage;
}
