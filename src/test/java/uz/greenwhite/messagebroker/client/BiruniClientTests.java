package uz.greenwhite.messagebroker.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.FileData;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponse;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponseSave;
import uz.greenwhite.messagebroker.util.AuthUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BiruniClientTests {
    @Mock
    private RestClient restClient;
    @Mock
    private RestClient.RequestHeadersUriSpec headersUriSpec;
    @Mock
    private RestClient.RequestHeadersSpec headersSpec;
    @Mock
    private HttpHeaders mockHeaders;
    @Mock
    private RestClient.RequestHeadersSpec.ConvertibleClientHttpResponse mockResponse;
    @Mock
    private RestClient.ResponseSpec responseSpec;
    @Mock
    private RestClient.RequestBodyUriSpec bodyUriSpec;
    @Mock
    private RestClient.RequestBodySpec bodySpec;

    private ApplicationConfig config;
    private BiruniClient biruniClient;

    private static final String TEST_REDIRECT_URL = "https://example.com/";
    private static final String TEST_RESPONSE_SAVE_URI = "test/uri/10";
    private static final String TEST_ARTEMIS_PREFIX = "/artemis/api/v1/queue";
    private static final String TEST_REQUEST_PREFIX = "https:/localhost:8080/b";
    private static final String TEST_REQUEST_URI = "/testRequest/uri";
    private static final String TEST_REQUEST_FULL = TEST_REQUEST_PREFIX + TEST_ARTEMIS_PREFIX + TEST_REQUEST_URI;
    private static final String TEST_REQUEST_FINAL = TEST_REQUEST_PREFIX + TEST_REQUEST_URI;
    private static final String TEST_REQUEST_PULL_URI = "test/pull/uri";
    private static final String TEST_CHECK_ROUTE_ACCESS_URI = "test/route/access";
    private static final String TEST_BASE_URL = TEST_REDIRECT_URL.replaceAll("/$", "");
    private static final int TEST_CONNECTION_TIMEOUT = 5;
    private static final String TEST_PARAMS = "testParams";
    private static final String TEST_AUTH = "basic";
    private static final String TEST_CONTENT_TYPE = MediaType.APPLICATION_JSON_VALUE;
    private static final int TEST_STATUS = HttpStatus.OK.value();
    private static final Map<String, String[]> TEST_PARAMETERS = Map.of("paramKey", new String[]{"paramVal1", "paramVal2", "paramVal3"});
    private static final Map<String, String> TEST_HEADERS = Map.of(HttpHeaders.AUTHORIZATION, TEST_AUTH, HttpHeaders.CONTENT_TYPE, TEST_CONTENT_TYPE);
    private static final String TEST_BODY = "testBody";
    private static final String TEST_USERNAME = "testUsername";
    private static final String TEST_PASSWORD = "testPassword";
    private static final String TEST_ID = "testId";
    private static final String TEST_COMPANY_ID = "10";

    @BeforeEach
    void setUp() {
        setupConfig();

        biruniClient = new BiruniClient(config);
    }

    @Test
    void testBiruniClientInitInvalidUrl() {
        config.setRedirectUrl(null);
        assertThrows(NullPointerException.class, () -> new BiruniClient(config));

        config.setRedirectUrl("    ");
        assertThrows(IllegalArgumentException.class, () -> new BiruniClient(config));
    }

    @Test
    void testBiruniClientInitBaseUrl() {
        RestClient restClient = (RestClient) ReflectionTestUtils.getField(biruniClient, "restClient");
        assertNotNull(restClient);

        var builder = ReflectionTestUtils.getField(restClient, "builder");
        String baseUrl = (String) ReflectionTestUtils.getField(builder, "baseUrl");

        assertEquals(TEST_BASE_URL, baseUrl);
    }

    @Test
    void testBiruniClientInitTimeout() {
        RestClient restClient = (RestClient) ReflectionTestUtils.getField(biruniClient, "restClient");
        var factory = (JdkClientHttpRequestFactory) ReflectionTestUtils.getField(restClient, "clientRequestFactory");
        Duration duration = (Duration) ReflectionTestUtils.getField(factory, "readTimeout");

        assertEquals(Duration.ofSeconds(TEST_CONNECTION_TIMEOUT), duration);
    }

    @Test
    void testBiruniClientInitMediaTypes() {
        RestClient restClient = (RestClient) ReflectionTestUtils.getField(biruniClient, "restClient");
        var converters = (ArrayList<MappingJackson2HttpMessageConverter>) ReflectionTestUtils.getField(restClient, "messageConverters");

        var converter = converters.getLast();
        List<MediaType> mediaTypes = converter.getSupportedMediaTypes();

        assertTrue(mediaTypes.contains(MediaType.TEXT_PLAIN));
        assertTrue(mediaTypes.contains(MediaType.APPLICATION_JSON));
    }

    @Test
    void testMakeSimpleRequestPost() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        when(restClient.post()).thenReturn(bodyUriSpec);
        when(bodyUriSpec.uri(any(Function.class))).thenReturn(bodySpec);
        when(bodySpec.headers(any(Consumer.class))).thenReturn(bodySpec);
        when(bodySpec.body(any(byte[].class))).thenReturn(bodySpec);
        setupMockResponse();

        SimpleMessage message = createSimpleMessage(HttpMethod.POST);

        Response actual = biruniClient.makeSimpleRequest(message);

        // Request
        verifyRequestHeaders();
        verify(bodySpec).body(TEST_BODY.getBytes());

        ArgumentCaptor<Function<UriBuilder, URI>> uriCaptor = ArgumentCaptor.forClass(Function.class);
        verify(bodyUriSpec).uri(uriCaptor.capture());
        Function<UriBuilder, URI> capturedFunction = uriCaptor.getValue();

        // Request URI
        URI result = capturedFunction.apply(UriComponentsBuilder.newInstance());
        assertEquals(TEST_REQUEST_FINAL +  buildParam(message), result.toString());

        // Request URI null Parameters
        message.setParameters(null);
        result = capturedFunction.apply(UriComponentsBuilder.newInstance());
        assertEquals(TEST_REQUEST_FINAL, result.toString());

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeSimpleRequestGet() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        when(restClient.get()).thenReturn(headersUriSpec);
        when(headersUriSpec.uri(any(Function.class))).thenReturn(headersSpec);
        when(headersSpec.headers(any(Consumer.class))).thenReturn(bodySpec);
        setupMockResponse();

        SimpleMessage message = createSimpleMessage(HttpMethod.GET);

        Response actual = biruniClient.makeSimpleRequest(message);

        // Request
        var consumerCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(headersSpec).headers(consumerCaptor.capture());
        consumerCaptor.getValue().accept(mockHeaders);
        verify(mockHeaders).add(HttpHeaders.AUTHORIZATION, TEST_AUTH);
        verify(mockHeaders).add(HttpHeaders.CONTENT_TYPE, TEST_CONTENT_TYPE);

        ArgumentCaptor<Function<UriBuilder, URI>> uriCaptor = ArgumentCaptor.forClass(Function.class);
        verify(headersUriSpec).uri(uriCaptor.capture());
        Function<UriBuilder, URI> capturedFunction = uriCaptor.getValue();

        // Request URI
        URI result = capturedFunction.apply(UriComponentsBuilder.newInstance());
        assertEquals(TEST_REQUEST_FINAL + buildParam(message), result.toString());

        // Request URI null Parameters
        message.setParameters(null);
        result = capturedFunction.apply(UriComponentsBuilder.newInstance());
        assertEquals(TEST_REQUEST_FINAL, result.toString());

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeSimpleRequestException() {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        when(restClient.get()).thenReturn(headersUriSpec);
        when(headersUriSpec.uri(anyString())).thenReturn(headersSpec);
        when(headersSpec.headers(any(Consumer.class))).thenReturn(bodySpec);
        when(bodySpec.exchange(any())).thenThrow(RuntimeException.class);

        SimpleMessage message = createSimpleMessage(HttpMethod.GET);

        assertThrows(RuntimeException.class, () -> biruniClient.makeSimpleRequest(message));
    }

    @Test
    void testMakeMediaRequest() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        setupMockResponse();

        Response actual = biruniClient.makeMediaRequest(createMediaUploadMessage());

        // Request
        verify(restClient).method(HttpMethod.POST);
        verify(bodyUriSpec).uri(TEST_REQUEST_FULL.replaceFirst(TEST_ARTEMIS_PREFIX, ""));
        verify(bodySpec).body(TEST_PARAMS);
        verifyRequestHeaders();

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeMediaRequestNullFiles() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockMediaRequest();
        setupMockResponse();

        MediaUploadMessage message = createMediaUploadMessage();
        message.setFiles(null);

        var expectedBody = buildBody(message.getParameters(), message.getFormData());

        Response actual = biruniClient.makeMediaRequest(message);

        // Request
        verify(bodyUriSpec).uri(TEST_REQUEST_FULL.replaceFirst(TEST_ARTEMIS_PREFIX, ""));
        verifyRequestHeaders();
        verify(bodySpec).body(expectedBody);

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeMediaRequestException() {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockMediaRequest();
        when(bodySpec.exchange(any())).thenThrow(RuntimeException.class);

        MediaUploadMessage message = createMediaUploadMessage();
        assertThrows(RuntimeException.class, () -> biruniClient.makeMediaRequest(message));

        message.setFiles(null);
        assertThrows(RuntimeException.class, () -> biruniClient.makeMediaRequest(message));
    }

    @Test
    void testCheckRouteAccess() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        setupMockResponse();

        Response actual = biruniClient.checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, Map.of("body", TEST_BODY));

        // Request
        verify(restClient).method(HttpMethod.POST);
        verify(bodyUriSpec).uri(TEST_BASE_URL + TEST_CHECK_ROUTE_ACCESS_URI);
        verify(bodySpec).body(Map.of("body", TEST_BODY));
        verifyRequestHeaders();

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testPullRequests() {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        when(restClient.get()).thenReturn(headersUriSpec);
        when(headersUriSpec.uri(anyString())).thenReturn(headersSpec);
        when(headersSpec.header(anyString(), anyString())).thenReturn(headersSpec);
        when(headersSpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.toEntity(any(ParameterizedTypeReference.class))).thenReturn(ResponseEntity.ok(List.of(createRequest())));

        List<Request> requests = biruniClient.pullRequests();

        // Request
        verify(headersUriSpec).uri(TEST_REDIRECT_URL + TEST_REQUEST_PULL_URI);
        verify(headersSpec).header(HttpHeaders.AUTHORIZATION, AuthUtil.generateBasicAuth(TEST_USERNAME, TEST_PASSWORD));

        // Response
        Request request = requests.getFirst();
        assertEquals(createRequest(), request);
    }

    @Test
    void testSaveResponse() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        setupMockResponse();

        Response actual = biruniClient.saveResponse(List.of(createRequestResponseSave()));

        // Request
        verify(restClient).method(HttpMethod.POST);
        verify(bodyUriSpec).uri(TEST_REDIRECT_URL + TEST_RESPONSE_SAVE_URI);
        verify(bodySpec).body(List.of(createRequestResponseSave()));
        var consumerCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(bodySpec).headers(consumerCaptor.capture());
        consumerCaptor.getValue().accept(mockHeaders);
        verify(mockHeaders).add(HttpHeaders.AUTHORIZATION, AuthUtil.generateBasicAuth(TEST_USERNAME, TEST_PASSWORD));

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeRequestPost() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        when(bodySpec.body(any(Object.class))).thenReturn(bodySpec);
        setupMockResponse();

        Response actual = ReflectionTestUtils.invokeMethod(
                biruniClient,
                "makeRequest",
                HttpMethod.POST, TEST_REDIRECT_URL, TEST_HEADERS, TEST_BODY
        );

        // Request
        verify(restClient).method(HttpMethod.POST);
        verify(bodyUriSpec).uri(TEST_REDIRECT_URL);
        verifyRequestHeaders();

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeRequestGet() throws IOException {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        setupMockResponse();

        Response actual = ReflectionTestUtils.invokeMethod(
                biruniClient,
                "makeRequest",
                HttpMethod.GET, TEST_REDIRECT_URL, TEST_HEADERS, TEST_BODY
        );

        // Request
        verify(restClient).method(HttpMethod.GET);
        verify(bodyUriSpec).uri(TEST_REDIRECT_URL);
        verifyRequestHeaders();
        verify(bodySpec).exchange(any());

        // Response
        assertEquals(createResponse(), actual);
    }

    @Test
    void testMakeRequestException() {
        ReflectionTestUtils.setField(biruniClient, "restClient", restClient);

        setupMockRequestMethod();
        when(bodySpec.exchange(any())).thenThrow(RuntimeException.class);

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(
                biruniClient,
                "makeRequest",
                HttpMethod.GET, TEST_REDIRECT_URL, Map.of(HttpHeaders.AUTHORIZATION, TEST_AUTH), TEST_BODY
        ));
    }

    private void setupConfig() {
        config = new ApplicationConfig();
        config.setRedirectUrl(TEST_REDIRECT_URL);
        config.setConnectionTimeout(TEST_CONNECTION_TIMEOUT);
        config.setResponseSaveUri(TEST_RESPONSE_SAVE_URI);
        config.setRequestPullUri(TEST_REQUEST_PULL_URI);
        config.setCheckRouteAccessUri(TEST_CHECK_ROUTE_ACCESS_URI);
        config.setUsername(TEST_USERNAME);
        config.setPassword(TEST_PASSWORD);
    }

    private MultiValueMap<String, HttpEntity<?>> buildBody(Map<String, String[]> parameters, Map<String, FileData> formData) {
        MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();

        parameters.forEach((s, strings) -> {
            for (String string : strings) {
                bodyBuilder.part(s, string).contentType(MediaType.TEXT_PLAIN);
            }
        });

        formData.forEach((s, fileData) -> bodyBuilder
                .part(s, fileData.getFileContent(), MediaType.valueOf(fileData.getContentType()))
                .filename(fileData.getFileName())
        );

        return bodyBuilder.build();
    }

    private Request createRequest() {
        Request request = new Request();

        request.setRequestId(TEST_ID);
        request.setCompanyId(TEST_COMPANY_ID);
        request.setBaseUrl(TEST_BASE_URL);
        request.setUri(TEST_RESPONSE_SAVE_URI);
        request.setBody(TEST_BODY);

        return request;
    }

    private void setupMockRequestMethod() {
        when(restClient.method(any(HttpMethod.class))).thenReturn(bodyUriSpec);
        when(bodyUriSpec.uri(anyString())).thenReturn(bodySpec);
        when(bodySpec.headers(any(Consumer.class))).thenReturn(bodySpec);
    }

    private void setupMockMediaRequest() {
        when(restClient.post()).thenReturn(bodyUriSpec);
        when(bodyUriSpec.uri(anyString())).thenReturn(bodySpec);
        when(bodySpec.headers(any(Consumer.class))).thenReturn(bodySpec);
        when(bodySpec.body(any(MultiValueMap.class))).thenReturn(bodySpec);
    }

    private void setupMockResponse() throws IOException {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.valueOf(TEST_CONTENT_TYPE));

        when(mockResponse.getStatusCode()).thenReturn(HttpStatus.valueOf(TEST_STATUS));
        when(mockResponse.getHeaders()).thenReturn(headers);
        when(mockResponse.getBody()).thenReturn(new ByteArrayInputStream(TEST_BODY.getBytes()));

        final Response response = Response.builder().build();

        when(bodySpec.exchange(argThat(lambda -> {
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
    }

    private StringBuilder buildParam(SimpleMessage message) {
        StringBuilder expectedParam = new StringBuilder("?");

        message.getParameters().forEach((s, strings) -> {
            for (int i = 0; i < strings.length; i++) {
                expectedParam.append(s).append("=").append(strings[i]);
                if (i != strings.length - 1) expectedParam.append("&");
            }
        });

        return expectedParam;
    }

    private void verifyRequestHeaders() {
        var consumerCaptor = ArgumentCaptor.forClass(Consumer.class);
        verify(bodySpec).headers(consumerCaptor.capture());
        consumerCaptor.getValue().accept(mockHeaders);
        verify(mockHeaders).add(HttpHeaders.AUTHORIZATION, TEST_AUTH);
        verify(mockHeaders).add(HttpHeaders.CONTENT_TYPE, TEST_CONTENT_TYPE);
    }

    private SimpleMessage createSimpleMessage(HttpMethod method) {
        File file = File.builder()
                .sha("testSha")
                .data("testData".getBytes())
                .build();

        return SimpleMessage.builder()
                .id(TEST_ID)
                .requestMethod(method.name())
                .requestURI(TEST_REQUEST_FULL)
                .parameters(TEST_PARAMETERS)
                .headers(TEST_HEADERS)
                .body(TEST_BODY.getBytes())
                .file(file)
                .build();
    }

    private MediaUploadMessage createMediaUploadMessage() {
        FileData fileData = new FileData("testFilename", TEST_CONTENT_TYPE, TEST_BODY.getBytes());

        File file1 = File.builder()
                .sha("testSha1")
                .data("testData1".getBytes())
                .build();
        File file2 = File.builder()
                .sha("testSha2")
                .data("testData2".getBytes())
                .build();

        return MediaUploadMessage.builder()
                .id(TEST_ID)
                .requestURI(TEST_REQUEST_FULL)
                .parameters(TEST_PARAMETERS)
                .headers(TEST_HEADERS)
                .formData(Map.of("testFormData", fileData))
                .files(List.of(file1, file2))
                .params(TEST_PARAMS)
                .build();
    }

    private RequestResponseSave<Object> createRequestResponseSave() {
        return RequestResponseSave.builder()
                .requestId(TEST_ID)
                .companyId(TEST_COMPANY_ID)
                .response(createRequestResponse())
                .build();
    }

    private RequestResponse<Object> createRequestResponse() {
        return RequestResponse.builder()
                .status(TEST_STATUS)
                .contentType(TEST_CONTENT_TYPE)
                .body(TEST_BODY)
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
