package uz.greenwhite.messagebroker.artemis.producer.v1.request;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestDestination;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class RequestProducerTests {
    @Mock
    private ArtemisClient client;
    @InjectMocks
    private RequestProducer producer;

    private static final String TEST_ID = "testId";
    private static final String TEST_BASE_URL = "testBaseUrl";
    private static final String TEST_URI = "testUri";
    private static final String TEST_PARAMS = "testParams";
    private static final String TEST_METHOD = "testMethod";
    private static final String TEST_AUTH = HttpHeaders.AUTHORIZATION;
    private static final String TEST_AUTH_VALUE = "basic";
    private static final String TEST_BODY = "testBody";
    private static final String TEST_STATUS_URI = "testStatusUri";
    private static final String TEST_CONTENT_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final int TEST_STATUS = HttpStatus.OK.value();

    @Test
    void testSendRequest() {
        producer.sendRequest(TEST_ID, createRequest());

        verify(client).sendRequestSendMessage(argThat(
                message -> message.getId().equals(TEST_ID)
                        && message.getBaseUrl().equals(TEST_BASE_URL)
                        && message.getUri().equals(TEST_URI) && message.getParams().equals(TEST_PARAMS)
                        && message.getMethod().equals(TEST_METHOD)
                        && message.getDestination().equals(RequestDestination.BROKER)
                        && message.getHeaders().containsKey(TEST_AUTH) && message.getHeaders().get(TEST_AUTH).equals(TEST_AUTH_VALUE)
                        && message.getBody().equals(TEST_BODY)));
    }

    @Test
    void testSendResponseLoad() {
        final long completionTime = 1000L;

        producer.sendResponseLoad(createRequestSendMessage(), TEST_STATUS_URI, completionTime);

        verify(client).sendResponseLoadMessage(argThat(
                message -> message.getId().equals(TEST_ID)
                        && message.getBaseUrl().equals(TEST_BASE_URL)
                        && message.getStatusUri().equals(TEST_STATUS_URI)
        ), eq(completionTime));
    }

    @Test
    void testSendResponseSave() {
        final String errorMessage = "testErrorMessage";

        producer.sendResponseSave(TEST_ID, createResponse(), errorMessage);

        verify(client).sendResponseSaveMessage(argThat(
                message -> message.getId().equals(TEST_ID)
                        && message.getResponse().getStatus() == TEST_STATUS
                        && message.getResponse().getContentType().equals(TEST_CONTENT_TYPE)
                        && Arrays.equals(message.getResponse().getBody(), TEST_BODY.getBytes())
                        && message.getErrorMessage().equals(errorMessage)
        ));
    }

    @Test
    void testSendResponseSaveWithoutError() {
        producer.sendResponseSave(TEST_ID, createResponse());

        verify(client).sendResponseSaveMessage(argThat(
                message -> message.getId().equals(TEST_ID)
                        && message.getResponse().getStatus() == TEST_STATUS
                        && message.getResponse().getContentType().equals(TEST_CONTENT_TYPE)
                        && Arrays.equals(message.getResponse().getBody(), TEST_BODY.getBytes())
                        && Objects.isNull(message.getErrorMessage())
        ));
    }

    @Test
    void testErrorResponseSave() {
        final String errorMessage = "testErrorMessage";

        producer.sendErrorResponseSave(TEST_ID, errorMessage);

        verify(client).sendResponseSaveMessage(argThat(
                message -> message.getId().equals(TEST_ID)
                        && Objects.isNull(message.getResponse())
                        && message.getErrorMessage().equals(errorMessage)
        ));
    }

    private Request createRequest() {
        Request request = new Request();
        request.setBaseUrl(TEST_BASE_URL);
        request.setUri(TEST_URI);
        request.setParams(TEST_PARAMS);
        request.setMethod(TEST_METHOD);
        request.setDestination(RequestDestination.BROKER);
        request.setHeaders(Map.of(TEST_AUTH, TEST_AUTH_VALUE));
        request.setBody(TEST_BODY);

        return request;
    }

    private RequestSendMessage createRequestSendMessage() {
        return RequestSendMessage.builder()
                .id(TEST_ID)
                .baseUrl(TEST_BASE_URL)
                .build();
    }

    private Response createResponse() {
        return Response.builder()
                .status(TEST_STATUS)
                .contentType(TEST_CONTENT_TYPE)
                .body(TEST_BODY.getBytes())
                .build();
    }
}
