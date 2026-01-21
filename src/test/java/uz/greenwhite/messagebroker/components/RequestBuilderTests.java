package uz.greenwhite.messagebroker.components;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;
import uz.greenwhite.messagebroker.config.ApplicationConfig;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RequestBuilderTests {
    @Mock
    private ConcurrentHashMap<String, RestClient> clientCache;
    @Mock
    private JdkClientHttpRequestFactory requestFactory;

    private RequestBuilder requestBuilder;

    private final String TEST_URL = "testUrl";
    private final String TEST_URI = "testUri";
    private final HttpMethod TEST_METHOD = HttpMethod.POST;
    private final String TEST_AUTH = "basic";
    private final Map<String, String> TEST_HEADERS = Map.of(HttpHeaders.AUTHORIZATION, TEST_AUTH, HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE);
    private final Object TEST_BODY = "testBody";

    @BeforeEach
    void setUp() {
        ApplicationConfig config = new ApplicationConfig();

        requestBuilder = new RequestBuilder(config);

        ReflectionTestUtils.setField(requestBuilder, "clientCache", clientCache);
        ReflectionTestUtils.setField(requestBuilder, "requestFactory", requestFactory);
    }

    @Test
    void testBuildRequestSpec() {
        clientCache = spy(new ConcurrentHashMap<>());
        ReflectionTestUtils.setField(requestBuilder, "clientCache", clientCache);

        var spec = requestBuilder.buildRequestSpec(TEST_URL, TEST_URI, TEST_METHOD, TEST_HEADERS, TEST_BODY);

        URI uri = (URI) ReflectionTestUtils.getField(spec, "uri");
        HttpMethod method = (HttpMethod) ReflectionTestUtils.getField(spec, "httpMethod");
        HttpHeaders headers = (HttpHeaders) ReflectionTestUtils.getField(spec, "headers");
        var body = ReflectionTestUtils.getField(spec, "body");

        assertNotNull(uri);
        assertEquals(TEST_URL + TEST_URI, uri.toString());
        assertNotNull(method);
        assertEquals(TEST_METHOD, method);
        assertNotNull(headers);
        assertEquals(headers.get(HttpHeaders.AUTHORIZATION).getFirst(), TEST_AUTH);
        assertEquals(headers.get(HttpHeaders.CONTENT_TYPE).getFirst(), MediaType.APPLICATION_PDF_VALUE);
        assertNotNull(body);
    }

    @Test
    void testBuildRequestSpecHeadersEmptyUrl() {
        clientCache = spy(new ConcurrentHashMap<>());
        ReflectionTestUtils.setField(requestBuilder, "clientCache", clientCache);

        var spec = requestBuilder.buildRequestSpec(TEST_URI, TEST_METHOD);

        URI uri = (URI) ReflectionTestUtils.getField(spec, "uri");

        assertNotNull(uri);
        assertEquals(TEST_URI, uri.toString());
    }

    @Test
    void testBuildRequestSpecHeadersBodyNull() {
        clientCache = spy(new ConcurrentHashMap<>());
        ReflectionTestUtils.setField(requestBuilder, "clientCache", clientCache);

        var spec = requestBuilder.buildRequestSpec(TEST_URL, TEST_URI, TEST_METHOD);

        HttpHeaders headers = (HttpHeaders) ReflectionTestUtils.getField(spec, "headers");
        var body = ReflectionTestUtils.getField(spec, "body");

        assertNull(headers);
        assertNull(body);
    }

    @Test
    void testGetOrCreateRestClient() {
        RestClient client = mock(RestClient.class);
        when(clientCache.computeIfAbsent(anyString(), any(Function.class))).thenReturn(client);

        client = requestBuilder.getOrCreateRestClient(TEST_URL);

        assertNotNull(client);
        verify(clientCache).computeIfAbsent(eq(TEST_URL), any(Function.class));
    }

    @Test
    void testCreateRestClient() {
        RestClient client = ReflectionTestUtils.invokeMethod(requestBuilder, "createRestClient", TEST_URL);

        assertNotNull(client);
        var builder = ReflectionTestUtils.getField(client, "builder");

        assertNotNull(builder);
        String url = (String) ReflectionTestUtils.getField(builder, "baseUrl");
        var factory = ReflectionTestUtils.getField(builder, "requestFactory");

        assertEquals(TEST_URL, url);
        assertInstanceOf(JdkClientHttpRequestFactory.class, factory);
    }

    @Test
    void testCleanup() {
        requestBuilder.cleanup();

        verify(clientCache).clear();
    }

}
