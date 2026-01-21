package uz.greenwhite.messagebroker.config;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@ConfigurationProperties(prefix = "bmb")
@Component
@RequiredArgsConstructor
@Data
public class ApplicationConfig {
    private String applicationUrl;
    private String redirectUrl;
    private String requestPullUri;
    private String responseSaveUri;
    private String username;
    private String password;
    private String checkRouteAccessUri;
    private int connectionTimeout;
    private int responseThresholdSize;
    private int callbackDelayTime;
    private List<String> authenticationHeaders;
    private List<String> allowedHeaders;

    @Value("${bmb.jms.convertor.type-id-property}")
    private String typeIdProperty;

    @Value("${bmb.jms.template.receive-timeout}")
    private long receiveTimeout;

    @Value("${bmb.request.retryable-statuses}")
    private List<Integer> requestRetryableStatuses;

    @Value("${bmb.request.completion-wait-time}")
    private long completionWaitTime;
}
