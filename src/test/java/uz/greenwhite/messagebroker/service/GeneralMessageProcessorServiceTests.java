package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.artemis.producer.v1.uploadfile.UploadFileMessageProducer;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.artemis.managment.Addresses;
import uz.greenwhite.messagebroker.artemis.managment.AddressConfig;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class GeneralMessageProcessorServiceTests {
    @Mock
    private ApplicationConfig config;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private TaskExecutor taskExecutor;
    @Mock
    private MessageTrackingService messageTrackingService;
    @Mock
    private BiruniClient biruniClient;
    @Mock
    private CallbackSender callbackSender;
    @Mock
    private UploadFileMessageProducer uploadFileMessageProducer;
    @Mock
    private AddressConfig defaultAddressConfig;
    @Mock
    private AddressConfig mediaAddressConfig;
    @Mock
    private AddressConfig integrationAddressConfig;
    @Mock
    private Addresses addresses;

    @InjectMocks
    private GeneralMessageProcessorService messageProcessor;

    private static final String TEST_RESULT_URI = "/artemis/api/v1/queue";
    private static final String TEST_MESSAGE_ID = "test-message-id";
    private static final int TEST_MAX_ATTEMPTS = 3;
    private final static List<Integer> RETRYABLE_STATUSES = List.of(409, 429, 500);

    @Test
    void processSimpleMessage() throws Exception {
        SimpleMessage message = SimpleMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(RETRYABLE_STATUSES.getFirst())
                .build();

        when(biruniClient.makeSimpleRequest(message)).thenReturn(testResponse);

        when(defaultAddressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "defaultAddressConfig", defaultAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processSimpleMessage(message, TEST_MAX_ATTEMPTS);


        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeSimpleRequest(message);
        verifyNoInteractions(uploadFileMessageProducer);
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void processSimpleMessageWithFile() throws Exception {
        File file = File.builder().build();

        SimpleMessage message = SimpleMessage.builder()
                .id(TEST_MESSAGE_ID)
                .file(file)
                .build();

        Response testResponse = Response.builder()
                .status(200)
                .build();

        when(biruniClient.makeSimpleRequest(message)).thenReturn(testResponse);
        ReflectionTestUtils.setField(messageProcessor, "defaultAddressConfig", defaultAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processSimpleMessage(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeSimpleRequest(message);
        verify(defaultAddressConfig).getMaxDeliveryAttempts();
        verify(uploadFileMessageProducer).send(message.getId(), message.getFile());
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void processSimpleMessageWithException() {
        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        SimpleMessage message = SimpleMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(RETRYABLE_STATUSES.getFirst())
                .build();

        when(biruniClient.makeSimpleRequest(message)).thenReturn(testResponse);

        when(defaultAddressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "defaultAddressConfig", defaultAddressConfig);


        assertThrows(Exception.class, () ->
                messageProcessor.processSimpleMessage(message, TEST_MAX_ATTEMPTS - 1));

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeSimpleRequest(message);
        verifyNoInteractions(uploadFileMessageProducer);
        verify(messageTrackingService, never()).setGeneralMessageResponse(message.getId(), testResponse);
        verify(messageTrackingService).resetGeneralMessageStatus(message.getId());
    }

    @Test
    void processSimpleMessageWithoutFile() throws Exception {
        SimpleMessage message = SimpleMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(200)
                .build();

        when(biruniClient.makeSimpleRequest(message)).thenReturn(testResponse);
        ReflectionTestUtils.setField(messageProcessor, "defaultAddressConfig", defaultAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processSimpleMessage(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeSimpleRequest(message);
        verify(defaultAddressConfig).getMaxDeliveryAttempts();
        verifyNoInteractions(uploadFileMessageProducer);
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void processMediaUpload() throws Exception {
        MediaUploadMessage message = MediaUploadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(RETRYABLE_STATUSES.getFirst())
                .build();

        when(biruniClient.makeMediaRequest(message)).thenReturn(testResponse);
        when(mediaAddressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "mediaAddressConfig", mediaAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processMediaUpload(message, TEST_MAX_ATTEMPTS);

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeMediaRequest(message);
        verify(mediaAddressConfig).getMaxDeliveryAttempts();
        verifyNoInteractions(uploadFileMessageProducer);
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void processMediaUploadWithException() {
        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        MediaUploadMessage message = MediaUploadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(RETRYABLE_STATUSES.getFirst())
                .build();

        when(biruniClient.makeMediaRequest(message)).thenReturn(testResponse);
        when(mediaAddressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "mediaAddressConfig", mediaAddressConfig);

        assertThrows(Exception.class,
                () -> messageProcessor.processMediaUpload(message, TEST_MAX_ATTEMPTS - 1));

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeMediaRequest(message);
        verifyNoInteractions(uploadFileMessageProducer);
    }

    @Test
    void processMediaUploadWithFile() throws Exception {
        List<File> files = List.of(File.builder().build());
        MediaUploadMessage message = MediaUploadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .files(files)
                .build();

        Response testResponse = Response.builder()
                .status(200)
                .build();

        when(biruniClient.makeMediaRequest(message)).thenReturn(testResponse);
        ReflectionTestUtils.setField(messageProcessor, "mediaAddressConfig", mediaAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processMediaUpload(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeMediaRequest(message);
        verify(mediaAddressConfig).getMaxDeliveryAttempts();
        verify(uploadFileMessageProducer).send(message.getId(), message.getFiles());
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void processMediaUploadWithoutFile() throws Exception {
        MediaUploadMessage message = MediaUploadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        Response testResponse = Response.builder()
                .status(200)
                .build();

        when(biruniClient.makeMediaRequest(message)).thenReturn(testResponse);
        ReflectionTestUtils.setField(messageProcessor, "mediaAddressConfig", mediaAddressConfig);

        MessageInfo messageInfo = mock(MessageInfo.class);
        when(messageTrackingService.setGeneralMessageResponse(TEST_MESSAGE_ID, testResponse)).thenReturn(messageInfo);

        messageProcessor.processMediaUpload(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).setInProgressGeneralMessageStatus(message.getId());
        verify(biruniClient).makeMediaRequest(message);
        verify(mediaAddressConfig).getMaxDeliveryAttempts();
        verifyNoInteractions(uploadFileMessageProducer);
        verify(messageTrackingService).setGeneralMessageResponse(message.getId(), testResponse);
        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void sendCallback() throws Exception {
        MessageInfo messageInfo = MessageInfo.builder().build();

        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(messageProcessor,
                "sendCallback", messageInfo, TEST_RESULT_URI));

        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void sendCallbackWithCatchingException() throws Exception {
        MessageInfo messageInfo = MessageInfo.builder().build();

        doThrow(new RuntimeException("Test exception"))
                .when(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);

        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(messageProcessor,
                "sendCallback", messageInfo, TEST_RESULT_URI));

        verify(callbackSender).sendCallback(messageInfo, TEST_RESULT_URI);
    }

    @Test
    void handleProcessingException() throws Exception {
        String expMessage = "Test exception";
        messageProcessor.handleProcessingException(TEST_MESSAGE_ID, TEST_MAX_ATTEMPTS, TEST_MAX_ATTEMPTS, new Exception(expMessage));

        verify(messageTrackingService).setGeneralErrorMessage(TEST_MESSAGE_ID, expMessage);
    }

    @Test
    void handleProcessingExceptionWithException() {
        assertThrows(Exception.class, () -> messageProcessor.handleProcessingException(
                TEST_MESSAGE_ID,
                TEST_MAX_ATTEMPTS - 1,
                TEST_MAX_ATTEMPTS,
                new Exception("Test exception"))
        );

        verify(messageTrackingService).resetGeneralMessageStatus(TEST_MESSAGE_ID);
    }
}