package uz.greenwhite.messagebroker.artemis.consumer.v1;

import jakarta.jms.Message;
import jakarta.jms.JMSException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.context.annotation.DependsOn;
import uz.greenwhite.messagebroker.artemis.managment.Destinations;
import uz.greenwhite.messagebroker.service.FileMessageConsumer;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.UploadFileMessage;
import uz.greenwhite.messagebroker.service.RequestMessageProcessorService;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.artemis.producer.v1.MessageCompletionTimePredictor;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;
import uz.greenwhite.messagebroker.service.GeneralMessageProcessorService;

@Component
@DependsOn("artemisManager")
@Slf4j
@RequiredArgsConstructor
public class MessageConsumer {
    private final Destinations destinations;
    private final GeneralMessageProcessorService generalMessageProcessorService;
    private final RequestMessageProcessorService requestMessageProcessorService;
    private final MessageCompletionTimePredictor messageCompletionTimePredictor;
    private final FileMessageConsumer fileMessageConsumer;

    @JmsListener(destination = "#{@destinations.defaultQueue}",
            containerFactory = "defaultJmsListenerContainerFactory")
    public void receiveDefaultMessage(SimpleMessage message, Message jmsMessage) throws Exception {
        try {
            long begin = System.currentTimeMillis();

            generalMessageProcessorService.processSimpleMessage(message, getAttemptCount(jmsMessage));

            long end = System.currentTimeMillis();
            long completionTime = end - begin;
            messageCompletionTimePredictor.updateAvgTime(destinations.defaultQueue, completionTime);
        } catch (Exception e) {
            log.error("Error processing message: {}", message.getId(), e);
            throw e;
        }
    }

    @JmsListener(destination = "#{@destinations.mediaQueue}",
            containerFactory = "mediaJmsListenerContainerFactory")
    public void receiveMediaMessage(MediaUploadMessage message, Message jmsMessage) throws Exception {
        try {
            long begin = System.currentTimeMillis();

            generalMessageProcessorService.processMediaUpload(message, getAttemptCount(jmsMessage));

            long end = System.currentTimeMillis();
            long completionTime = end - begin;
            messageCompletionTimePredictor.updateAvgTime(destinations.mediaQueue, completionTime);
        } catch (Exception e) {
            log.error("Error processing media message: {}", message.getId(), e);
            throw e;
        }
    }

    @JmsListener(destination = "#{@destinations.integrationQueue}",
            containerFactory = "orderJmsListenerContainerFactory")
    public void receiveOrderMessage(OrderMessage message, Message jmsMessage) throws Exception {
        try {
            long begin = System.currentTimeMillis();

            generalMessageProcessorService.processOrderMessage(message, getAttemptCount(jmsMessage));

            long end = System.currentTimeMillis();
            long completionTime = end - begin;
            messageCompletionTimePredictor.updateAvgTime(destinations.integrationQueue, completionTime);
        } catch (Exception e) {
            log.error("Error processing order message: {}", message.getId(), e);
            throw e;
        }
    }

    @JmsListener(destination = "#{@destinations.requestSendQueue}",
            containerFactory = "requestJmsListenerContainerFactory")
    public void receiveRequestMessage(RequestSendMessage message, Message jmsMessage) throws Exception {
        try {
            requestMessageProcessorService.processRequestSend(message, getAttemptCount(jmsMessage));
        } catch (Exception e) {
            log.error("Error processing request message: {}", message.getId(), e);
            throw e;
        }
    }

    @JmsListener(destination = "#{@destinations.responseLoadQueue}",
            containerFactory = "responseLoadJmsListenerContainerFactory")
    public void receiveResponseLoadMessage(ResponseLoadMessage message, Message jmsMessage) throws Exception {
        try {
            requestMessageProcessorService.processResponseLoad(message, getAttemptCount(jmsMessage));
        } catch (Exception e) {
            log.error("Error processing response load message: {}", message.getId(), e);
            throw e;
        }
    }

    @JmsListener(destination = "#{@destinations.responseSaveQueue}",
            containerFactory = "responseSaveJmsListenerContainerFactory")
    public void receiveResponseSaveMessage(ResponseSaveMessage message, Message jmsMessage) throws Exception {
        try {
            requestMessageProcessorService.processResponseSave(message, getAttemptCount(jmsMessage));
        } catch (Exception e) {
            log.error("Error processing response load message: {}", message.getId(), e);
            throw e;
        }
    }

    private int getAttemptCount(Message jmsMessage) throws JMSException {
        return jmsMessage.getIntProperty("JMSXDeliveryCount");
    }

    @JmsListener(destination = "#{destinations.uploadFileQueue}",
            containerFactory = "uploadFileJmsListenerContainerFactory")
    public void receiveUploadFileMessage(UploadFileMessage message) throws Exception {
        try {
            fileMessageConsumer.consume(message);
        } catch (Exception e) {
            log.error("Error processing upload file message id: {} sha: {}", message.getId(), message.getFile().getSha(), e);
            throw e;
        }
    }
}