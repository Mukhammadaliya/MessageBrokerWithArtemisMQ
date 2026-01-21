package uz.greenwhite.messagebroker.model.api.v1.general;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProducerResponse<T> {
    @JsonProperty("request_id")
    private String requestId;
    @JsonProperty("status")
    private MessageStatus status;
    @JsonProperty("completion_time")
    private Long completionTime;
    @JsonProperty("status_url")
    private String statusUrl;
    @JsonProperty("result_status_code")
    private Integer resultStatusCode;
    @JsonProperty("result_content_type")
    private String resultContentType;
    @JsonProperty("result")
    private T result;
    @JsonProperty("result_url")
    private String resultUrl;
    @JsonProperty("error_message")
    private String errorMessage;
}