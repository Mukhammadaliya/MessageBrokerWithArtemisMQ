package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;

import java.util.stream.Stream;
import java.nio.charset.StandardCharsets;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
public class CallbackSenderTests {
    @Mock
    private ApplicationConfig config;
    @Mock
    private RestClient restClient;
    @Mock
    private RestClient.RequestBodyUriSpec requestUriSpec;
    @Mock
    private RestClient.RequestBodySpec requestBodySpec;

    private CallbackSender sender;

    private static final String TEST_ID = "test-id";
    private static final String TEST_RESULT_URI = "/api/v1/queue";
    private static final String TEST_CALLBACK_URL = "http://localhost:8081/callback";
    private static final String TEST_JSON_BODY = "{\"key\":\"value\"}";

    @BeforeEach
    void setUp() {
        sender = new CallbackSender(config, new ObjectMapper());
    }

    @Test
    void sendCallbackUrlNull() throws Exception {
        ReflectionTestUtils.setField(sender, "restClient", restClient);

        MessageInfo info = MessageInfo.builder()
                .callbackUrl(null)
                .build();

        sender.sendCallback(info, TEST_RESULT_URI);

        verify(restClient, never()).post();
    }

    @ParameterizedTest
    @MethodSource("getContentTypes")
    void sendCallback(int responseThresholdSize, String contentType) throws Exception {
        when(restClient.post()).thenReturn(requestUriSpec);
        when(requestUriSpec.uri(anyString())).thenReturn(requestUriSpec);
        when(requestUriSpec.contentType(any(MediaType.class))).thenReturn(requestUriSpec);
        when(requestUriSpec.body(any(ProducerResponse.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.exchange(any())).thenReturn(HttpStatusCode.valueOf(200));
        when(config.getResponseThresholdSize()).thenReturn(responseThresholdSize);

        ReflectionTestUtils.setField(sender, "restClient", restClient);

        Response response = Response.builder()
                .status(200)
                .contentType(contentType)
                .body(TEST_JSON_BODY.getBytes(StandardCharsets.UTF_8))
                .build();

        MessageInfo info = MessageInfo.builder()
                .id(TEST_ID)
                .status(MessageStatus.COMPLETED)
                .response(response)
                .callbackUrl(TEST_CALLBACK_URL)
                .build();

        sender.sendCallback(info, TEST_RESULT_URI);

        verify(restClient).post();
        verify(requestUriSpec).uri(TEST_CALLBACK_URL);
        verify(requestUriSpec).contentType(MediaType.APPLICATION_JSON);
        verify(requestUriSpec).body(any(ProducerResponse.class));
    }

    public static Stream<Arguments> getContentTypes() {
        return Stream.of(
                Arguments.of(1024, MediaType.APPLICATION_JSON_VALUE),
                Arguments.of(1024, MediaType.TEXT_PLAIN_VALUE),
                Arguments.of(-1, MediaType.TEXT_PLAIN_VALUE),
                Arguments.of(1024, MediaType.IMAGE_GIF_VALUE));
    }

    @ParameterizedTest
    @MethodSource("getNotFinishedStatuses")
    void sendCallback(MessageStatus status) throws Exception {
        when(restClient.post()).thenReturn(requestUriSpec);
        when(requestUriSpec.uri(anyString())).thenReturn(requestUriSpec);
        when(requestUriSpec.contentType(any(MediaType.class))).thenReturn(requestUriSpec);
        when(requestUriSpec.body(any(ProducerResponse.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.exchange(any())).thenReturn(HttpStatusCode.valueOf(200));

        ReflectionTestUtils.setField(sender, "restClient", restClient);

        MessageInfo info = MessageInfo.builder()
                .id(TEST_ID)
                .status(status)
                .callbackUrl(TEST_CALLBACK_URL)
                .build();

        sender.sendCallback(info, TEST_RESULT_URI);

        verify(restClient).post();
        verify(requestUriSpec).uri(TEST_CALLBACK_URL);
        verify(requestUriSpec).contentType(MediaType.APPLICATION_JSON);
        verify(requestUriSpec).body(any(ProducerResponse.class));
    }

    public static Stream<Arguments> getNotFinishedStatuses() {
        return Stream.of(
                Arguments.of(MessageStatus.ACCEPTED),
                Arguments.of(MessageStatus.IN_PROGRESS));
    }

    @Test
    void sendCallbackException() {
        when(restClient.post()).thenReturn(requestUriSpec);
        when(requestUriSpec.uri(anyString())).thenReturn(requestUriSpec);
        when(requestUriSpec.contentType(any(MediaType.class))).thenReturn(requestUriSpec);
        when(requestUriSpec.body(any(ProducerResponse.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.exchange(any())).thenReturn(HttpStatusCode.valueOf(501));

        ReflectionTestUtils.setField(sender, "restClient", restClient);

        MessageInfo info = MessageInfo.builder()
                .callbackUrl(TEST_CALLBACK_URL)
                .status(MessageStatus.FAILED)
                .errorMessage("Test error message")
                .build();

        assertThrows(Exception.class, () -> sender.sendCallback(info, TEST_RESULT_URI));

        verify(restClient).post();
        verify(requestUriSpec).uri(TEST_CALLBACK_URL);
        verify(requestUriSpec).contentType(MediaType.APPLICATION_JSON);
        verify(requestUriSpec).body(any(ProducerResponse.class));
    }

    @Test
    void getResultUrl() {
        String applicationUrl = "http://localhost:8080";
        when(config.getApplicationUrl()).thenReturn(applicationUrl);

        String result = ReflectionTestUtils.invokeMethod(sender, "getResultUrl", TEST_ID, TEST_RESULT_URI);

        String expectedResult = String.format("%s%s/result/%s", applicationUrl, TEST_RESULT_URI, TEST_ID);
        assertEquals(expectedResult, result);
    }
}