package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.provider.Arguments;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.client.BrokerClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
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
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;

import java.util.Map;
import java.util.List;
import java.util.Arrays;
import java.util.HashMap;
import java.util.stream.Stream;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class RequestMessageProcessorServiceTests {
    @Mock
    private ApplicationConfig config;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private TaskExecutor taskExecutor;
    @Mock
    private MessageTrackingService messageTrackingService;
    @Mock
    private BrokerClient brokerClient;
    @Mock
    private RequestService requestService;
    @Mock
    private CallbackService callbackService;
    @Mock
    private RequestProducer requestProducer;
    @Mock
    private AddressConfig addressConfig;
    @Mock
    private Addresses addresses;
    @Mock
    private OAuth2ProviderService oAuth2ProviderService;

    private static final String TEST_MESSAGE_ID = "test-message-id";
    private static final String TEST_EXTERNAL_ID = "test-external-id";
    private static final int TEST_MAX_ATTEMPTS = 3;
    private static final List<Integer> RETRYABLE_STATUSES = List.of(409, 429, 500);
    private static final String TEST_TEXT_PLAIN = "test result";
    private static final Map<String, String> TEST_JSON = Map.of("key", "value");

    private static final ObjectMapper mapper = new ObjectMapper();

    @InjectMocks
    private RequestMessageProcessorService messageProcessor;

    @Test
    void processRequestSendToBrokerSuccess() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .destination(RequestDestination.BROKER)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<String> producerResponse = ProducerResponse.<String>builder()
                .requestId(TEST_EXTERNAL_ID)
                .completionTime(1000L)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .status(200)
                .build();

        when(brokerClient.sendRequest(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS - 1);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());
        captor.getValue().run();

        verify(callbackService).saveExternalId(TEST_EXTERNAL_ID, TEST_MESSAGE_ID);
        verify(requestProducer).sendResponseLoad(message, producerResponse.getStatusUrl(), producerResponse.getCompletionTime());
        verify(requestService).executeSyncRequest(TEST_MESSAGE_ID);
    }

    @Test
    void processRequestSendToBrokerSuccess2() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .destination(RequestDestination.BROKER)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<String> producerResponse = ProducerResponse.<String>builder()
                .requestId(TEST_EXTERNAL_ID)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .status(200)
                .build();

        when(brokerClient.sendRequest(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);
        when(config.getCompletionWaitTime()).thenReturn(5000L);

        messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS - 1);

        verify(callbackService).saveExternalId(TEST_EXTERNAL_ID, TEST_MESSAGE_ID);
        verify(requestProducer).sendResponseLoad(message, producerResponse.getStatusUrl(), 5000L);
    }

    @Test
    void processRequestSendToBrokerFailed() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .headers(new HashMap<>())
                .destination(RequestDestination.BROKER)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<String> producerResponse = ProducerResponse.<String>builder()
                .requestId(TEST_EXTERNAL_ID)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .status(500)
                .build();

        when(brokerClient.sendRequest(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);

        messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer).sendErrorResponseSave(eq(TEST_MESSAGE_ID), anyString());
        verify(callbackService, never()).saveExternalId(TEST_EXTERNAL_ID, TEST_MESSAGE_ID);
    }

    @Test
    void processRequestSendToApplication() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .destination(RequestDestination.APPLICATION)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        Response response = Response.builder()
                .status(200)
                .build();

        when(brokerClient.sendRequest(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);

        messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS);
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());
        captor.getValue().run();

        verify(requestProducer).sendResponseSave(TEST_MESSAGE_ID, response);
        verify(requestService).executeSyncRequest(TEST_MESSAGE_ID);
    }

    @Test
    void processRequestSendToApplicationWithException() {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .destination(RequestDestination.APPLICATION)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        Response response = Response.builder()
                .status(409)
                .build();

        when(brokerClient.sendRequest(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        assertThrows(Exception.class, () ->
                messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS - 1));

        verify(requestProducer, never()).sendResponseSave(TEST_MESSAGE_ID, response);
    }

    @Test
    void processRequestSendStatusCompleted() throws Exception {
        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(true);

        messageProcessor.processRequestSend(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).isRequestMessageCompleted(TEST_MESSAGE_ID);
        verify(messageTrackingService, never()).setInProgressRequestMessageStatus(any());
        verify(brokerClient, never()).sendRequest(any());
        verify(requestProducer, never()).sendResponseSave(any(), any());
        verify(callbackService, never()).saveExternalId(any(), any());
        verify(requestProducer, never()).sendResponseLoad(any(), anyString(), anyLong());
        verify(requestProducer, never()).sendErrorResponseSave(any(), anyString());
    }

    @Test
    void addAuthorizationHeader() {
        Map<String, String> headers = new HashMap<>();
        headers.put(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);

        String testAuthorizationHeader = "Bearer test-access-token";
        Token token = mock(Token.class);

        when(token.getAuthorizationHeader()).thenReturn(testAuthorizationHeader);
        when(oAuth2ProviderService.getToken(anyString())).thenReturn(token);

        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .oAuth2Provider("test-provider")
                .headers(headers)
                .build();

        ReflectionTestUtils.invokeMethod(messageProcessor, "addAuthorizationHeader", message);

        Map<String, String> result = message.getHeaders();

        assertNotNull(result);
        assertTrue(result.containsKey(HttpHeaders.AUTHORIZATION));
        assertEquals(testAuthorizationHeader, result.get(HttpHeaders.AUTHORIZATION));
        assertTrue(result.containsKey(HttpHeaders.CONTENT_TYPE));
        assertEquals(MediaType.APPLICATION_JSON_VALUE, result.get(HttpHeaders.CONTENT_TYPE));

        verify(oAuth2ProviderService).getToken("test-provider");
        verify(token).getAuthorizationHeader();
    }

    @Test
    void addAuthorizationHeaderWithException() {
        when(oAuth2ProviderService.getToken(anyString())).thenThrow(new RuntimeException("Test exp"));

        RequestSendMessage message = RequestSendMessage.builder()
                .id(TEST_MESSAGE_ID)
                .oAuth2Provider("test-provider")
                .build();

        ReflectionTestUtils.invokeMethod(messageProcessor, "addAuthorizationHeader", message);

        assertNull(message.getHeaders());
        verify(oAuth2ProviderService).getToken("test-provider");
    }

    @Test
    void processResponseLoadNotSuccessful() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);
        Response response = Response.builder()
                .status(401).build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer).sendErrorResponseSave(message.getId(), "Get status request is not successful");
        verify(requestProducer, never()).sendResponseSave(eq(message.getId()), any());
    }

    @ParameterizedTest
    @MethodSource("notReadyMessageStatus")
    void processResponseLoadWithExceptionNotReady(MessageStatus status) throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<?> producerResponse = ProducerResponse.builder()
                .status(status)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .status(200)
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        assertThrows(Exception.class, () -> messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS - 1));

        verify(requestProducer, never()).sendErrorResponseSave(message.getId(), "Response is not ready");
        verify(requestProducer, never()).sendResponseSave(eq(message.getId()), any());
    }

    @ParameterizedTest
    @MethodSource("notReadyMessageStatus")
    void processResponseLoadNotReady(MessageStatus status) throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<?> producerResponse = ProducerResponse.builder()
                .status(status)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .status(200)
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer).sendErrorResponseSave(message.getId(), "Response is not ready");
        verify(requestProducer, never()).sendResponseSave(eq(message.getId()), any());
    }

    private static Stream<Arguments> notReadyMessageStatus() {
        return Stream.of(
                Arguments.of(MessageStatus.ACCEPTED),
                Arguments.of(MessageStatus.IN_PROGRESS)
        );
    }

    @Test
    void processResponseLoadStatusCompleted() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(true);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS - 1);
        verify(messageTrackingService).isRequestMessageCompleted(TEST_MESSAGE_ID);
        verify(brokerClient, never()).getStatus(any());
        verify(requestProducer, never()).sendResponseSave(any(), any());
    }

    @Test
    void processResponseLoadFailed() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<?> producerResponse = ProducerResponse.builder()
                .status(MessageStatus.FAILED)
                .errorMessage("Test error message")
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .status(200)
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer).sendErrorResponseSave(message.getId(), producerResponse.getErrorMessage());
        verify(requestProducer, never()).sendResponseSave(eq(message.getId()), any());
    }


    @ParameterizedTest
    @MethodSource("processResponseLoadData")
    void processResponseLoadCompleted(Object result, byte[] body, String contentType) throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        var producerResponse = ProducerResponse.builder()
                .status(MessageStatus.COMPLETED)
                .result(result)
                .resultContentType(contentType)
                .resultStatusCode(200)
                .build();

        Response response = Response.builder()
                .status(200)
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer, never()).sendErrorResponseSave(eq(message.getId()), anyString());
        verify(requestProducer).sendResponseSave(eq(message.getId()), argThat(r ->
                r.getStatus() == producerResponse.getResultStatusCode()
                && r.getContentType().equals(producerResponse.getResultContentType())
                && Arrays.equals(r.getBody(), body)
        ));
    }

    public static Stream<Arguments> processResponseLoadData() throws JsonProcessingException {
        return Stream.of(
                Arguments.of(TEST_TEXT_PLAIN, TEST_TEXT_PLAIN.getBytes(), MediaType.TEXT_PLAIN_VALUE),
                Arguments.of(TEST_JSON, mapper.writeValueAsBytes(TEST_JSON), MediaType.APPLICATION_JSON_VALUE),
                Arguments.of(TEST_JSON, mapper.writeValueAsBytes(TEST_JSON), MediaType.TEXT_PLAIN_VALUE));
    }

    @Test
    void processResponseLoadCompletedResultNull() throws Exception {
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        ProducerResponse<?> producerResponse = ProducerResponse.builder()
                .status(MessageStatus.COMPLETED)
                .resultUrl("/api/v1/queue/result" + message.getId())
                .build();

        ObjectMapper mapper = new ObjectMapper();
        Response response = Response.builder()
                .status(200)
                .body(mapper.writeValueAsString(producerResponse).getBytes())
                .build();

        when(brokerClient.getStatus(message)).thenReturn(response);
        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);
        ReflectionTestUtils.setField(messageProcessor, "objectMapper", mapper);

        Response testResponse = Response.builder()
                .status(200)
                .contentType(MediaType.TEXT_PLAIN.toString())
                .body("Test result".getBytes()).build();

        when(brokerClient.getResult(message.getBaseUrl(), producerResponse.getResultUrl())).thenReturn(testResponse);

        messageProcessor.processResponseLoad(message, TEST_MAX_ATTEMPTS);

        verify(requestProducer, never()).sendErrorResponseSave(eq(message.getId()), anyString());
        verify(requestProducer).sendResponseSave(eq(message.getId()), argThat(r ->
                r.getStatus() == testResponse.getStatus()
                && r.getContentType().equals(testResponse.getContentType())
                && Arrays.equals(r.getBody(), testResponse.getBody())
        ));
    }

    @Test
    void processResponseSave() throws Exception {
        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        Response response = Response.builder()
                .status(200).build();
        when(requestService.saveResponse(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);

        messageProcessor.processResponseSave(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).isRequestMessageCompleted(TEST_MESSAGE_ID);
        verify(requestService).saveResponse(message);
        verify(messageTrackingService).setRequestMessageResponse(TEST_MESSAGE_ID, response);
    }

    @Test
    void processResponseSaveStatusCompleted() throws Exception {
        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(true);

        messageProcessor.processResponseSave(message, TEST_MAX_ATTEMPTS - 1);

        verify(messageTrackingService).isRequestMessageCompleted(TEST_MESSAGE_ID);
        verify(requestService, never()).saveResponse(any());
        verify(messageTrackingService, never()).setRequestMessageResponse(any(), any());
    }

    @Test
    void processResponseSaveException() throws Exception {
        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        Response response = Response.builder()
                .status(409).build();
        when(requestService.saveResponse(message)).thenReturn(response);

        when(addressConfig.getMaxDeliveryAttempts()).thenReturn(TEST_MAX_ATTEMPTS);
        ReflectionTestUtils.setField(messageProcessor, "addressConfig", addressConfig);

        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        assertThrows(Exception.class, () ->
                messageProcessor.processResponseSave(message, TEST_MAX_ATTEMPTS - 1));

        verify(messageTrackingService).isRequestMessageCompleted(TEST_MESSAGE_ID);
        verify(messageTrackingService).resetRequestMessageStatus(TEST_MESSAGE_ID);
        verify(messageTrackingService, never()).setRequestMessageResponse(TEST_MESSAGE_ID, response);
    }

    @Test
    void handleProcessingException() throws Exception {
        String expMessage = "Test exception";
        messageProcessor.handleProcessingException(TEST_MESSAGE_ID, TEST_MAX_ATTEMPTS, TEST_MAX_ATTEMPTS, new Exception(expMessage));

        verify(messageTrackingService).setRequestErrorMessage(TEST_MESSAGE_ID, expMessage);
    }

    @Test
    void handleProcessingExceptionWithException() {
        assertThrows(Exception.class, () -> messageProcessor.handleProcessingException(
                TEST_MESSAGE_ID,
                TEST_MAX_ATTEMPTS - 1,
                TEST_MAX_ATTEMPTS,
                new Exception("Test exception"))
        );

        verify(messageTrackingService).resetRequestMessageStatus(TEST_MESSAGE_ID);
    }
}