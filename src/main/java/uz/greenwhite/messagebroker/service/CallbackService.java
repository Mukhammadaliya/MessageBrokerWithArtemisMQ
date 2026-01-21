package uz.greenwhite.messagebroker.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.util.ConvertorUtil;
import uz.greenwhite.messagebroker.client.BrokerClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.artemis.producer.v1.request.RequestProducer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class CallbackService {
    private final BrokerClient brokerClient;
    private final RequestProducer requestProducer;
    private final MessageTrackingService messageTrackingService;
    private final Map<String, String> externalIds = new ConcurrentHashMap<>();

    public void handleCallback(ProducerResponse<Object> producerResponse) {
        String messageId = externalIds.get(producerResponse.getRequestId());

        if (messageId == null) {
            throw new RuntimeException("Message id not found or already callback handled");
        }

        if (messageTrackingService.isRequestMessageCompleted(messageId)) {
            return;
        }

        if (producerResponse.getStatus() == MessageStatus.FAILED) {
            requestProducer.sendErrorResponseSave(messageId, producerResponse.getErrorMessage());
            return;
        }

        Response response;
        if (producerResponse.getResult() == null) {
            response = brokerClient.getResult(producerResponse.getResultUrl());
        } else {
            byte[] body = ConvertorUtil.getObjectAsBytes(producerResponse.getResult(), producerResponse.getResultContentType());

            response = Response.builder()
                    .status(producerResponse.getResultStatusCode())
                    .contentType(producerResponse.getResultContentType())
                    .body(body).build();
        }

        requestProducer.sendResponseSave(messageId, response);

        externalIds.remove(producerResponse.getRequestId());
    }

    public void saveExternalId(String externalId, String messageId) {
        externalIds.put(externalId, messageId);
    }
}
