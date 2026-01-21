package uz.greenwhite.messagebroker.util;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class HttpUtilTests {
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        request.addHeader("Content-Type", "application/json");
        request.addHeader("Authorization", "basic");
        request.addHeader("Content-Encoding", "UTF-8");
    }

    @Test
    void testEmptyList() {
        List<String> headers = Collections.emptyList();

        Map<String, String> result = HttpUtil.headersToMap(request, headers);

        assertTrue(result.isEmpty());
    }

    @Test
    void testAllHeaders() {
        List<String> allowedHeaders = Arrays.asList("Content-Type", "Authorization");

        Map<String, String> result = HttpUtil.headersToMap(request, allowedHeaders);

        assertEquals(2, result.size());
        assertEquals("application/json", result.get("Content-Type"));
        assertEquals("basic", result.get("Authorization"));
    }

    @Test
    void testPresentHeaders() {
        List<String> allowedHeaders = Arrays.asList("Content-Type", "Content-Encoding", "Content-Length");

        Map<String, String> result = HttpUtil.headersToMap(request, allowedHeaders);

        assertEquals(2, result.size());
        assertEquals("application/json", result.get("Content-Type"));
        assertEquals("UTF-8", result.get("Content-Encoding"));
        assertNull(result.get("Authorization"));
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 201, 202, 203, 204, 205, 206, 299})
    void testIs2xxSuccessful(int statusCode) {
        boolean isSuccess = HttpUtil.is2xxSuccessful(statusCode);
        assertTrue(isSuccess);
    }

    @ParameterizedTest
    @ValueSource(ints = {100, 199, 300, 404, 500})
    void testIs2xxFailed(int statusCode) {
        boolean isSuccess = HttpUtil.is2xxSuccessful(statusCode);
        assertFalse(isSuccess);
    }
}