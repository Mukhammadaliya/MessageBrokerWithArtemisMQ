package uz.greenwhite.messagebroker.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import uz.greenwhite.messagebroker.util.HttpUtil;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.util.ConvertorUtil;
import uz.greenwhite.messagebroker.client.BrokerClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.artemis.enums.Address;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.artemis.managment.Addresses;
import uz.greenwhite.messagebroker.oauth2.OAuth2ProviderService;
import uz.greenwhite.messagebroker.artemis.managment.AddressConfig;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestDestination;
import uz.greenwhite.messagebroker.artemis.producer.v1.request.RequestProducer;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;

import java.util.Map;
import java.util.HashMap;

@Service
@Slf4j
public class RequestMessageProcessorService extends MessageProcessorService {
    private final BrokerClient brokerClient;
    private final RequestService requestService;
    private final CallbackService callbackService;
    private final RequestProducer requestProducer;
    private final AddressConfig addressConfig;
    private final OAuth2ProviderService oAuth2ProviderService;

    public RequestMessageProcessorService(ApplicationConfig config, ObjectMapper objectMapper, MessageTrackingService messageTrackingService,
                                          TaskExecutor taskExecutor, BrokerClient brokerClient, RequestService requestService, CallbackService callbackService, RequestProducer requestProducer, Addresses addresses, OAuth2ProviderService oAuth2ProviderService) {
        super(config, objectMapper, taskExecutor, messageTrackingService);
        this.brokerClient = brokerClient;
        this.requestService = requestService;
        this.callbackService = callbackService;
        this.requestProducer = requestProducer;
        this.addressConfig = addresses.getAddressConfig(Address.V1_REQUEST);
        this.oAuth2ProviderService = oAuth2ProviderService;
    }

    public void processRequestSend(RequestSendMessage message, int attemptCount) throws Exception {
        try {
            if (messageTrackingService.isRequestMessageCompleted(message.getId())) {
                log.warn("Process Request Send: Request message with id {} already completed", message.getId());
                return;
            }

            messageTrackingService.setInProgressRequestMessageStatus(message.getId());

            if (message.getDestination().equals(RequestDestination.BROKER)) {
                if (message.getHeaders() == null)
                    message.setHeaders(new HashMap<>());

                message.getHeaders().put("x-callback-url", config.getApplicationUrl() + "/artemis/api/v1/callback");
            } else {
                addAuthorizationHeader(message);
            }

            Response response = brokerClient.sendRequest(message);

            checkForRetry(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), response);

            taskExecutor.executeTask(() -> requestService.executeSyncRequest(message.getId()));

            if (message.getDestination().equals(RequestDestination.APPLICATION)) {
                requestProducer.sendResponseSave(message.getId(), response);
            } else {
                if (HttpUtil.is2xxSuccessful(response.getStatus())) {
                    ProducerResponse<String> producerResponse = objectMapper.readValue(response.getBody(), new TypeReference<>() {});
                    long completionTime = producerResponse.getCompletionTime() == null ? config.getCompletionWaitTime() : producerResponse.getCompletionTime();

                    callbackService.saveExternalId(producerResponse.getRequestId(), message.getId());

                    requestProducer.sendResponseLoad(message, producerResponse.getStatusUrl(), completionTime);
                } else {
                    String errorMessage = String.format("Send request to broker is not successful. Status: %s | Error Message: %s", response.getStatus(), new String(response.getBody()));
                    requestProducer.sendErrorResponseSave(message.getId(), errorMessage);
                }
            }
        } catch (Exception e) {
            handleProcessingException(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), e);
        }
    }

    private void addAuthorizationHeader(RequestSendMessage message) {
        try {
            if (message.getOAuth2Provider() == null) return;

            Map<String, String> headers = message.getHeaders();
            if (headers == null)
                headers = new HashMap<>();

            Token token = oAuth2ProviderService.getToken(message.getOAuth2Provider());

            headers.put(HttpHeaders.AUTHORIZATION, token.getAuthorizationHeader());

            message.setHeaders(headers);
        } catch (Exception e) {
            log.warn("Failed to add Authorization header. MessageId: {} | Error Message: {}", message.getId(), e.getMessage());
        }
    }

    public void processResponseLoad(ResponseLoadMessage message, int attemptCount) throws Exception {
        try {
            if (messageTrackingService.isRequestMessageCompleted(message.getId())) {
                log.warn("Process Response Load: Request message with id {} already completed. ", message.getId());
                return;
            }

            Response response = brokerClient.getStatus(message);

            checkForRetry(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), response);

            if (!HttpUtil.is2xxSuccessful(response.getStatus())) {
                requestProducer.sendErrorResponseSave(message.getId(), "Get status request is not successful");
                return;
            }

            ProducerResponse<Object> producerResponse = objectMapper.readValue(response.getBody(), new TypeReference<>() {
            });

            if (producerResponse.getStatus() == MessageStatus.ACCEPTED || producerResponse.getStatus() == MessageStatus.IN_PROGRESS) {
                if (attemptCount < addressConfig.getMaxDeliveryAttempts()) {
                    throw new RuntimeException("Response is not ready for request id " + message.getId());
                }
                requestProducer.sendErrorResponseSave(message.getId(), "Response is not ready");
                return;
            }

            if (producerResponse.getStatus() == MessageStatus.FAILED) {
                requestProducer.sendErrorResponseSave(message.getId(), producerResponse.getErrorMessage());
                return;
            }

            if (producerResponse.getResult() != null) {
                byte[] body = ConvertorUtil.getObjectAsBytes(producerResponse.getResult(), producerResponse.getResultContentType());

                response = Response.builder()
                        .status(producerResponse.getResultStatusCode())
                        .contentType(producerResponse.getResultContentType())
                        .body(body).build();
            } else {
                response = brokerClient.getResult(message.getBaseUrl(), producerResponse.getResultUrl());
            }

            requestProducer.sendResponseSave(message.getId(), response);
        } catch (Exception e) {
            handleProcessingException(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), e);
        }
    }

    public void processResponseSave(ResponseSaveMessage message, int attemptCount) throws Exception {
        try {
            if (messageTrackingService.isRequestMessageCompleted(message.getId())) {
                log.warn("Process Response Save: Request message with id {} already completed.", message.getId());
                return;
            }

            Response response = requestService.saveResponse(message);

            checkForRetry(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), response);

            messageTrackingService.setRequestMessageResponse(message.getId(), response);
        } catch (Exception e) {
            handleProcessingException(message.getId(), attemptCount, addressConfig.getMaxDeliveryAttempts(), e);
        }
    }

    @Override
    protected MessageInfo handleProcessingException(String messageId, int attemptCount, int maxAttempts, Exception e) throws Exception {
        if (attemptCount < maxAttempts) {
            messageTrackingService.resetRequestMessageStatus(messageId);
            throw e;
        }
        return messageTrackingService.setRequestErrorMessage(messageId, e.getMessage());
    }
}
