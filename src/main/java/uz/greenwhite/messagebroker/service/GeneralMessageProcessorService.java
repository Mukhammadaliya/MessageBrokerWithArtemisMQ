package uz.greenwhite.messagebroker.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import uz.greenwhite.messagebroker.artemis.enums.Address;
import uz.greenwhite.messagebroker.artemis.managment.Addresses;
import uz.greenwhite.messagebroker.artemis.managment.AddressConfig;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;
import uz.greenwhite.messagebroker.artemis.producer.v1.uploadfile.UploadFileMessageProducer;

import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class GeneralMessageProcessorService extends MessageProcessorService {
    private final BiruniClient biruniClient;
    private final CallbackSender callbackSender;
    private final AddressConfig defaultAddressConfig;
    private final AddressConfig mediaAddressConfig;
    private final AddressConfig integrationAddressConfig;
    private final UploadFileMessageProducer uploadFileMessageProducer;

    public GeneralMessageProcessorService(ApplicationConfig config, ObjectMapper objectMapper, TaskExecutor taskExecutor,
                                          MessageTrackingService messageTrackingService, BiruniClient biruniClient,
                                          CallbackSender callbackSender, Addresses addresses, UploadFileMessageProducer uploadFileMessageProducer) {
        super(config, objectMapper, taskExecutor, messageTrackingService);
        this.biruniClient = biruniClient;
        this.callbackSender = callbackSender;

        this.defaultAddressConfig = addresses.getAddressConfig(Address.V1_DEFAULT);
        this.mediaAddressConfig = addresses.getAddressConfig(Address.V1_MEDIA);
        this.integrationAddressConfig = addresses.getAddressConfig(Address.V1_INTEGRATION);
        this.uploadFileMessageProducer = uploadFileMessageProducer;
    }

    public void processSimpleMessage(SimpleMessage message, int attemptCount) throws Exception {
        MessageInfo info;
        try {
            messageTrackingService.setInProgressGeneralMessageStatus(message.getId());

            var response = biruniClient.makeSimpleRequest(message);

            checkForRetry(message.getId(), attemptCount, defaultAddressConfig.getMaxDeliveryAttempts(), response);

            if (response.getStatus() == 200 && message.getFile() != null) {
                uploadFileMessageProducer.send(message.getId(), message.getFile());
            }

            info = messageTrackingService.setGeneralMessageResponse(message.getId(), response);
        } catch (Exception e) {
            info = handleProcessingException(message.getId(), attemptCount, defaultAddressConfig.getMaxDeliveryAttempts(), e);
        }

        sendCallback(info, "/artemis/api/v1/queue");
    }

    public void processMediaUpload(MediaUploadMessage message, int attemptCount) throws Exception {
        MessageInfo info;

        try {
            messageTrackingService.setInProgressGeneralMessageStatus(message.getId());

            var response = biruniClient.makeMediaRequest(message);

            checkForRetry(message.getId(), attemptCount, mediaAddressConfig.getMaxDeliveryAttempts(), response);

            if (response.getStatus() == 200 && message.getFiles() != null) {
                uploadFileMessageProducer.send(message.getId(), message.getFiles());
            }

            info = messageTrackingService.setGeneralMessageResponse(message.getId(), response);
        } catch (Exception e) {
            info = handleProcessingException(message.getId(), attemptCount, mediaAddressConfig.getMaxDeliveryAttempts(), e);
        }

        sendCallback(info, "/artemis/api/v1/queue");
    }

    public void processOrderMessage(OrderMessage message, int attemptCount) throws Exception {
        MessageInfo info;

        try {
            messageTrackingService.setInProgressGeneralMessageStatus(message.getId());

            var response = biruniClient.makeOrderRequest(message);

            checkForRetry(message.getId(), attemptCount, integrationAddressConfig.getMaxDeliveryAttempts(), response);

            info = messageTrackingService.setGeneralMessageResponse(message.getId(), response);
        } catch (Exception e) {
            info = handleProcessingException(message.getId(), attemptCount, integrationAddressConfig.getMaxDeliveryAttempts(), e);
        }

        MessageInfo messageInfo = info;
        taskExecutor.createTask(config.getCallbackDelayTime(), TimeUnit.SECONDS, () -> sendCallback(messageInfo, "/artemis/api/v1/s24/integration"));
    }

    private void sendCallback(MessageInfo info, String resultUri) {
        try {
            callbackSender.sendCallback(info, resultUri);
        } catch (Exception e) {
            log.error("Error sending callback for requestId: {} to url: {}", info.getId(), info.getCallbackUrl(), e);
        }
    }

    @Override
    protected MessageInfo handleProcessingException(String messageId, int attemptCount, int maxAttempts, Exception e) throws Exception {
        if (attemptCount < maxAttempts) {
            messageTrackingService.resetGeneralMessageStatus(messageId);
            throw e;
        }
        return messageTrackingService.setGeneralErrorMessage(messageId, e.getMessage());
    }
}
