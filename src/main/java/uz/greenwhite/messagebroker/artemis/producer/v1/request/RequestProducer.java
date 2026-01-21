package uz.greenwhite.messagebroker.artemis.producer.v1.request;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;

@Component
@RequiredArgsConstructor
@Slf4j
public class RequestProducer {
    private final ArtemisClient artemisClient;

    public void sendRequest(String id, Request request) {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(id)
                .baseUrl(request.getBaseUrl())
                .uri(request.getUri())
                .params(request.getParams())
                .method(request.getMethod())
                .destination(request.getDestination())
                .oAuth2Provider(request.getOAuth2Provider())
                .headers(request.getHeaders())
                .body(request.getBody())
                .build();

        artemisClient.sendRequestSendMessage(message);
    }

    public void sendResponseLoad(RequestSendMessage requestSendMessage, String statusUri, long completionTime) {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(requestSendMessage.getId())
                .baseUrl(requestSendMessage.getBaseUrl())
                .statusUri(statusUri)
                .build();

        artemisClient.sendResponseLoadMessage(message, completionTime);
    }

    public void sendResponseSave(String id, Response response, String errorMessage) {
        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(id)
                .response(response)
                .errorMessage(errorMessage)
                .build();

        artemisClient.sendResponseSaveMessage(message);
    }

    public void sendResponseSave(String id, Response response) {
        sendResponseSave(id, response, null);
    }

    public void sendErrorResponseSave(String id, String errorMessage) {
        sendResponseSave(id, null, errorMessage);
    }
}
