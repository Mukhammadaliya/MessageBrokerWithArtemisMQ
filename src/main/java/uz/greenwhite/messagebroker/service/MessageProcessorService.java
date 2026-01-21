package uz.greenwhite.messagebroker.service;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.config.ApplicationConfig;

@Slf4j
@RequiredArgsConstructor
public abstract class MessageProcessorService {
    protected final ApplicationConfig config;
    protected final ObjectMapper objectMapper;
    protected final TaskExecutor taskExecutor;
    protected final MessageTrackingService messageTrackingService;

    protected abstract MessageInfo handleProcessingException(String messageId, int attemptCount, int maxAttempts, Exception e) throws Exception;

    protected void checkForRetry(String id, int attemptCount, int maxAttempts, Response response) {
        if (attemptCount >= maxAttempts) {
            log.warn("Message id {} max attempts ({}) reached. Status: {}", id, maxAttempts, response.getStatus());
            return;
        }

        if (config.getRequestRetryableStatuses().contains(response.getStatus())) {
            String errorMsg = String.format("Retryable status %d on attempt %d/%d. message: %s", response.getStatus(), attemptCount, maxAttempts, new String(response.getBody()));
            log.warn(errorMsg);
            throw new RuntimeException(errorMsg);
        }
    }
}
