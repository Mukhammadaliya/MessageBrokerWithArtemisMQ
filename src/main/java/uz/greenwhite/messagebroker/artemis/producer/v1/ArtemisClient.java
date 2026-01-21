package uz.greenwhite.messagebroker.artemis.producer.v1;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.JmsException;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Qualifier;
import uz.greenwhite.messagebroker.artemis.managment.Destinations;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.UploadFileMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;

@Component
@Slf4j
@RequiredArgsConstructor
public class ArtemisClient {
    private final JmsTemplate jmsTemplate;
    @Qualifier("delayedJmsTemplate")
    private final JmsTemplate delayedJmsTemplate;
    private final Destinations destinations;
    private final MessageCompletionTimePredictor predictor;

    private void convertAndSend(String destination, Object message) {
        try {
            jmsTemplate.convertAndSend(destination, message);
        } catch (JmsException e) {
            log.error("Failed to send message to Artemis", e);
            throw new RuntimeException("Failed to queue message");
        }
    }

    private void convertAndSend(String destination, Object message, long deliveryDelay) {
        try {
            delayedJmsTemplate.setDeliveryDelay(deliveryDelay);
            delayedJmsTemplate.convertAndSend(destination, message);
        } catch (JmsException e) {
            log.error("Failed to send message to Artemis", e);
            throw new RuntimeException("Failed to queue message");
        }
    }

    private Long sendAndPredictCompletion(String destination, Object message) {
        convertAndSend(destination, message);
        return predictor.getCompletionTime(destination);
    }

    public Long sendSimpleMessage(SimpleMessage message) {
        return sendAndPredictCompletion(destinations.defaultQueue, message);
    }

    public Long sendMediaUploadMessage(MediaUploadMessage message) {
        return sendAndPredictCompletion(destinations.mediaQueue, message);
    }

    public Long sendOrderMessage(OrderMessage message) {
        return sendAndPredictCompletion(destinations.integrationQueue, message);
    }

    public void sendRequestSendMessage(RequestSendMessage message) {
        convertAndSend(destinations.requestSendQueue, message);
    }

    public void sendResponseLoadMessage(ResponseLoadMessage message, long deliveryDelay) {
        convertAndSend(destinations.responseLoadQueue, message, deliveryDelay);
    }

    public void sendResponseSaveMessage(ResponseSaveMessage message) {
        convertAndSend(destinations.responseSaveQueue, message);
    }

    public void sendUploadFileMessage(UploadFileMessage message) {
        convertAndSend(destinations.uploadFileQueue, message);
    }
}
