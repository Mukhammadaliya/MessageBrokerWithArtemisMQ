package uz.greenwhite.messagebroker.service;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.exp.AuthenticationException;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.util.HttpUtil;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthenticationServiceTests {
    @Mock
    private BiruniClient biruniClient;
    @Mock
    private ApplicationConfig config;
    @Mock
    private HttpServletRequest request;

    @InjectMocks
    private AuthenticationService authenticationService;

    private Response response;

    private final String TEST_BASE_URL = "https://redirectUri.com";
    private final String TEST_ROUTE_URI = "/testRouteUri";
    private final String TEST_BODY = "testBody";
    private final Map<String, String> TEST_ROUTE_BODY = Map.of("route_uri", TEST_ROUTE_URI);
    private final String TEST_CONTENT_TYPE = "application/json";
    private final Map<String, String> TEST_HEADERS = Map.of("Authorization", "basic", "Content-Type", "application/json", "Content-Encoding", "UTF-8");

    @BeforeEach
    void setUp() {
        response = Response.builder().
                status(200).
                contentType(TEST_CONTENT_TYPE).
                body(TEST_BODY.getBytes()).build();
    }

    @Test
    public void testCheckRouteAccessSendMessage() {
        when(request.getRequestURI()).thenReturn("/artemis/api/v1/queue/b".concat(TEST_ROUTE_URI));
        when(config.getAuthenticationHeaders()).thenReturn(TEST_HEADERS.keySet().stream().toList());
        when(config.getRedirectUrl()).thenReturn(TEST_BASE_URL);
        when(biruniClient.checkRouteAccess(anyString(), anyMap(), anyMap())).thenReturn(response);

        try (MockedStatic<HttpUtil> httpUtilStatic = Mockito.mockStatic(HttpUtil.class)) {
            httpUtilStatic.when(() -> HttpUtil.headersToMap(any(), any())).thenReturn(TEST_HEADERS);

            assertDoesNotThrow(() -> authenticationService.checkRouteAccessSendMessage(request));

            verify(biruniClient).checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, TEST_ROUTE_BODY);
        }
    }

    @Test
    public void testCheckRouteAccessCreateOrder() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("x-request-route-uri", "/b".concat(TEST_ROUTE_URI));
        request.addHeader("x-integration-redirect-url", TEST_BASE_URL);
        when(config.getAuthenticationHeaders()).thenReturn(TEST_HEADERS.keySet().stream().toList());
        when(biruniClient.checkRouteAccess(anyString(), anyMap(), anyMap())).thenReturn(response);

        try (MockedStatic<HttpUtil> httpUtilStatic = Mockito.mockStatic(HttpUtil.class)) {
            httpUtilStatic.when(() -> HttpUtil.headersToMap(any(), any())).thenReturn(TEST_HEADERS);

            assertDoesNotThrow(() -> authenticationService.checkRouteAccessCreateOrder(request));

            verify(biruniClient).checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, TEST_ROUTE_BODY);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 404})
    public void testCheckRouteAccess(int inputStatus) {
        response.setStatus(inputStatus);
        when(biruniClient.checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, TEST_ROUTE_BODY)).thenReturn(response);

        ReflectionTestUtils.invokeMethod(authenticationService, "checkRouteAccess", TEST_BASE_URL, TEST_ROUTE_URI, TEST_HEADERS);

        verify(biruniClient).checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, TEST_ROUTE_BODY);
    }

    @ParameterizedTest
    @ValueSource(ints = {100, 199, 201, 403, 500})
    public void testCheckRouteAccessException(int inputStatus) {
        response.setStatus(inputStatus);
        when(biruniClient.checkRouteAccess(TEST_BASE_URL, TEST_HEADERS, TEST_ROUTE_BODY)).thenReturn(response);

        AuthenticationException exception = assertThrows(
                AuthenticationException.class,
                () -> ReflectionTestUtils.invokeMethod(authenticationService, "checkRouteAccess", TEST_BASE_URL, TEST_ROUTE_URI, TEST_HEADERS)
        );

        assertEquals(TEST_BODY, exception.getMessage());
    }
}
