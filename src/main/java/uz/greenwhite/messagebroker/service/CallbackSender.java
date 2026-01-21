package uz.greenwhite.messagebroker.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
@Slf4j
public class CallbackSender {
    private final ApplicationConfig config;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public CallbackSender(ApplicationConfig config, ObjectMapper objectMapper) {
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.getConnectionTimeout()));

        this.config = config;
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.objectMapper = objectMapper;
    }

    @Retryable(retryFor = {Exception.class}, maxAttempts = 3, backoff = @Backoff(delay = 1000, multiplier = 1))
    public void sendCallback(MessageInfo info, String resultUri) throws Exception {
        if (info.getCallbackUrl() == null) return;

        var responseBuilder = ProducerResponse.builder()
                .requestId(info.getId())
                .status(info.getStatus());

        if (info.getStatus() == MessageStatus.COMPLETED) {
            var infoResponse = info.getResponse();

            responseBuilder.resultStatusCode(infoResponse.getStatus());

            if (infoResponse.getBody().length < config.getResponseThresholdSize()) {
                var mediaType = MediaType.valueOf(infoResponse.getContentType());

                responseBuilder.resultContentType(infoResponse.getContentType());

                if (mediaType.isCompatibleWith(MediaType.APPLICATION_JSON)) {
                    responseBuilder.result(objectMapper.readTree(infoResponse.getBody()));
                } else if (mediaType.isCompatibleWith(MediaType.TEXT_PLAIN)) {
                    responseBuilder.result(new String(infoResponse.getBody(), StandardCharsets.UTF_8));
                } else {
                    responseBuilder.resultUrl(getResultUrl(info.getId(), resultUri));
                }
            } else responseBuilder.resultUrl(getResultUrl(info.getId(), resultUri));
        } else if (info.getStatus() == MessageStatus.FAILED) {
            responseBuilder.errorMessage(info.getErrorMessage());
        }

        var response = restClient.post()
                .uri(info.getCallbackUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .body(responseBuilder.build())
                .exchange((req, resp) -> resp.getStatusCode());

        if (response.isError())
            throw new Exception("Failed to send callback to url: " + info.getCallbackUrl() + " with status: " + response.value());
    }

    private String getResultUrl(String id, String resultUri) {
        return config.getApplicationUrl() + resultUri + "/result/" + id;
    }

//    private String generateSignature() {
//        return null;
//    }
}
