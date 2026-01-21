package uz.greenwhite.messagebroker.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import uz.greenwhite.messagebroker.components.RequestBuilder;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BrokerClientTests {
    @Mock
    private RequestBuilder requestBuilder;
    @Mock
    private RestClient.RequestBodySpec requestBodySpec;
    @InjectMocks
    private BrokerClient brokerClient;

    private static final String TEST_BASE_URL = "testBaseUrl";
    private static final String TEST_URI = "testUri";
    private static final String TEST_PARAMS = "testParams";
    private static final HttpMethod TEST_METHOD = HttpMethod.POST;
    private static final String TEST_AUTH = "basic";
    private static final String TEST_CONTENT_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final int TEST_STATUS = HttpStatus.OK.value();
    private static final Map<String, String> TEST_HEADERS = Map.of(HttpHeaders.AUTHORIZATION, TEST_AUTH, HttpHeaders.CONTENT_TYPE, TEST_CONTENT_TYPE);
    private static final String TEST_BODY = "testBody";

    @Test
    void testSendRequest() {
        when(requestBuilder.buildRequestSpec(anyString(), anyString(), any(HttpMethod.class), any(Map.class), any())).thenReturn(requestBodySpec);
        RequestSendMessage message = RequestSendMessage.builder()
                .baseUrl(TEST_BASE_URL)
                .uri(TEST_URI)
                .params(TEST_PARAMS)
                .method(TEST_METHOD.toString())
                .headers(TEST_HEADERS)
                .body(TEST_BODY)
                .build();

        brokerClient.sendRequest(message);

        verify(requestBuilder).buildRequestSpec(TEST_BASE_URL, TEST_URI + TEST_PARAMS, TEST_METHOD, TEST_HEADERS, TEST_BODY);
    }

    @Test
    void testSendRequestNulls() {
        when(requestBuilder.buildRequestSpec(anyString(), anyString(), any(HttpMethod.class), any(Map.class), any())).thenReturn(requestBodySpec);
        RequestSendMessage message = RequestSendMessage.builder()
                .baseUrl(TEST_BASE_URL)
                .uri(TEST_URI)
                .method(TEST_METHOD.toString())
                .headers(TEST_HEADERS)
                .body(TEST_BODY)
                .build();

        brokerClient.sendRequest(message);

        verify(requestBuilder).buildRequestSpec(TEST_BASE_URL, TEST_URI, TEST_METHOD, TEST_HEADERS, TEST_BODY);
    }

    @Test
    void testGetStatus() {
        when(requestBuilder.buildRequestSpec(anyString(), anyString(), any(HttpMethod.class))).thenReturn(requestBodySpec);
        ResponseLoadMessage message = ResponseLoadMessage.builder()
                .baseUrl(TEST_BASE_URL)
                .statusUri(TEST_URI)
                .build();

        brokerClient.getStatus(message);

        verify(requestBuilder).buildRequestSpec(TEST_BASE_URL, TEST_URI, HttpMethod.GET);
    }

    @Test
    void testGetResult() {
        when(requestBuilder.buildRequestSpec(anyString(), anyString(), any(HttpMethod.class))).thenReturn(requestBodySpec);

        brokerClient.getResult(TEST_BASE_URL, TEST_URI);

        verify(requestBuilder).buildRequestSpec(TEST_BASE_URL, TEST_URI, HttpMethod.GET);
    }

    @Test
    void testGetResultOnlyUrl() {
        when(requestBuilder.buildRequestSpec(anyString(), any(HttpMethod.class))).thenReturn(requestBodySpec);

        brokerClient.getResult(TEST_BASE_URL);

        verify(requestBuilder).buildRequestSpec(TEST_BASE_URL, HttpMethod.GET);
    }


    @Test
    void testExchange() throws IOException {
        RestClient.RequestBodySpec requestSpec = mock(RestClient.RequestBodySpec.class);
        var mockResponse = mock(RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse.class);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf(TEST_CONTENT_TYPE));

        when(mockResponse.getStatusCode()).thenReturn(HttpStatus.valueOf(TEST_STATUS));
        when(mockResponse.getHeaders()).thenReturn(headers);
        when(mockResponse.getBody()).thenReturn(new ByteArrayInputStream(TEST_BODY.getBytes()));

        final Response response = Response.builder().build();

        when(requestSpec.exchange(argThat(lambda -> {
            try {
                Response lambdaResult = (Response) lambda.exchange(null, mockResponse);

                response.setStatus(lambdaResult.getStatus());
                response.setContentType(lambdaResult.getContentType());
                response.setBody(new String(lambdaResult.getBody()).getBytes());

                return true;
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }))).thenReturn(response);

        Response actual = ReflectionTestUtils.invokeMethod(brokerClient, "exchange", requestSpec);

        verify(requestSpec).exchange(any());

        assertNotNull(actual);
        assertEquals(TEST_STATUS, actual.getStatus());
        assertEquals(TEST_CONTENT_TYPE, actual.getContentType());
        assertArrayEquals(TEST_BODY.getBytes(), actual.getBody());
    }
}
