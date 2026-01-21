package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import uz.greenwhite.messagebroker.client.BrokerClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.artemis.producer.v1.request.RequestProducer;

import java.util.Map;
import java.util.Arrays;
import java.util.stream.Stream;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
public class CallbackServiceTests {
    @Mock
    private BrokerClient brokerClient;
    @Mock
    private RequestProducer requestProducer;
    @Mock
    private MessageTrackingService messageTrackingService;
    @Mock
    private Map<String, String> externalIds;
    @InjectMocks
    private CallbackService callbackService;

    private static final String TEST_REQUEST_ID = "test-request-id";
    private static final String TEST_MESSAGE_ID = "test-message-id";
    private static final String TEST_TEXT_PLAIN = "test result";
    private static final Map<String, String> TEST_JSON = Map.of("key", "value");

    private static final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    public void setUp() {
        ReflectionTestUtils.setField(callbackService, "externalIds", externalIds);
    }

    @Test
    void handleCallbackMessageIdNull() {
        when(externalIds.get(TEST_REQUEST_ID)).thenReturn(null);

        ProducerResponse<Object> producerResponse = ProducerResponse.builder()
                .requestId(TEST_REQUEST_ID)
                .build();

        RuntimeException exception = assertThrows(RuntimeException.class, () -> callbackService.handleCallback(producerResponse));

        assertEquals("Message id not found or already callback handled", exception.getMessage());

        verify(messageTrackingService, never()).isRequestMessageCompleted(anyString());

        verifyNoMoreInteractions(messageTrackingService, requestProducer, brokerClient);
        verify(externalIds, never()).remove(anyString());
    }

    @Test
    void handleCallbackMessageStatusCompleted() {
        when(externalIds.get(TEST_REQUEST_ID)).thenReturn(TEST_MESSAGE_ID);
        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(true);

        ProducerResponse<Object> producerResponse = ProducerResponse.builder()
                .requestId(TEST_REQUEST_ID)
                .build();

        callbackService.handleCallback(producerResponse);

        verifyNoMoreInteractions(requestProducer, brokerClient);
        verify(externalIds, never()).remove(anyString());
    }

    @Test
    void handleCallbackMessageStatusFailed() {
        when(externalIds.get(TEST_REQUEST_ID)).thenReturn(TEST_MESSAGE_ID);
        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        String errorMessage = "Error message";
        ProducerResponse<Object> producerResponse = ProducerResponse.builder()
                .requestId(TEST_REQUEST_ID)
                .status(MessageStatus.FAILED)
                .errorMessage(errorMessage)
                .build();

        callbackService.handleCallback(producerResponse);

        verify(requestProducer).sendErrorResponseSave(TEST_MESSAGE_ID, errorMessage);
        verifyNoInteractions(brokerClient);
        verify(externalIds, never()).remove(anyString());
    }

    @ParameterizedTest
    @MethodSource("processResponseLoadData")
    void handleCallbackWithResult(Object result, byte[] body, String contentType) {
        when(externalIds.get(TEST_REQUEST_ID)).thenReturn(TEST_MESSAGE_ID);
        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        int testResultStatusCode = 200;
        ProducerResponse<Object> producerResponse = ProducerResponse.builder()
                .requestId(TEST_REQUEST_ID)
                .status(MessageStatus.COMPLETED)
                .result(result)
                .resultStatusCode(testResultStatusCode)
                .resultContentType(contentType)
                .build();

        callbackService.handleCallback(producerResponse);

        verify(requestProducer).sendResponseSave(eq(TEST_MESSAGE_ID), argThat(response ->
                response.getStatus() == testResultStatusCode
                && response.getContentType().equals(contentType)
                && Arrays.equals(response.getBody(), body)
        ));
        verify(externalIds).remove(TEST_REQUEST_ID);
        verify(requestProducer, never()).sendErrorResponseSave(any(), any());
        verify(brokerClient, never()).getResult(any());
    }

    public static Stream<Arguments> processResponseLoadData() throws JsonProcessingException {
        return Stream.of(
                Arguments.of(TEST_TEXT_PLAIN, TEST_TEXT_PLAIN.getBytes(), MediaType.TEXT_PLAIN_VALUE),
                Arguments.of(TEST_JSON, mapper.writeValueAsBytes(TEST_JSON), MediaType.APPLICATION_JSON_VALUE),
                Arguments.of(TEST_JSON, mapper.writeValueAsBytes(TEST_JSON), MediaType.TEXT_PLAIN_VALUE));
    }

    @Test
    void handleCallback() {
        when(externalIds.get(TEST_REQUEST_ID)).thenReturn(TEST_MESSAGE_ID);
        when(messageTrackingService.isRequestMessageCompleted(TEST_MESSAGE_ID)).thenReturn(false);

        String testResultUrl = "/artemis/api/v1/queue/result/" + TEST_REQUEST_ID;
        byte[] testResult = "test-result".getBytes();
        int testResultStatusCode = 200;
        Response response = Response.builder()
                .status(testResultStatusCode)
                .body(testResult)
                .contentType(MediaType.TEXT_PLAIN.toString())
                .build();
        when(brokerClient.getResult(testResultUrl)).thenReturn(response);

        ProducerResponse<Object> producerResponse = ProducerResponse.builder()
                .requestId(TEST_REQUEST_ID)
                .status(MessageStatus.COMPLETED)
                .resultUrl(testResultUrl)
                .build();
        callbackService.handleCallback(producerResponse);

        verify(brokerClient).getResult(testResultUrl);
        verify(requestProducer).sendResponseSave(eq(TEST_MESSAGE_ID), argThat(actualResponse ->
                actualResponse.getStatus() == testResultStatusCode
                && actualResponse.getContentType().equals(MediaType.TEXT_PLAIN.toString())
                && Arrays.equals(actualResponse.getBody(), testResult)
        ));
        verify(externalIds).remove(TEST_REQUEST_ID);
        verify(requestProducer, never()).sendErrorResponseSave(any(), any());
    }

    @Test
    void saveExternalId() {
        callbackService.saveExternalId(TEST_REQUEST_ID, TEST_MESSAGE_ID);

        verify(externalIds).put(TEST_REQUEST_ID, TEST_MESSAGE_ID);
    }
}