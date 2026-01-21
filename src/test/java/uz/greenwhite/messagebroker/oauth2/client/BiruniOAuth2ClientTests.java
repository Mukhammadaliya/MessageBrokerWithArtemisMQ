package uz.greenwhite.messagebroker.oauth2.client;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.RestClient;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.platform.commons.util.ReflectionUtils;
import org.springframework.test.util.ReflectionTestUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import uz.greenwhite.messagebroker.oauth2.GrantType;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.components.RequestBuilder;
import uz.greenwhite.messagebroker.oauth2.model.OAuth2TokenRequest;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

import java.util.Map;
import java.util.Random;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class BiruniOAuth2ClientTests {
    @Mock
    private RequestBuilder requestBuilder;
    @Mock
    private RestClient.RequestBodySpec requestBodySpec;
    @Mock
    private RestClient.RequestBodySpec contentTypeSpec;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String TEST_TOKEN_URL = "https://auth.example.com/token";
    private static final String TEST_CLIENT_ID = "test-client";
    private static final String TEST_CLIENT_SECRET = "test-secret";
    private static final String TEST_ACCESS_TOKEN = "test-access-token";
    private static final String TEST_REFRESH_TOKEN = "test-refresh-token";
    private static final String TEST_TOKEN_TYPE = "Bearer";
    private static final long TEST_EXPIRES_IN = 3600;

    @Test
    void getName() {
        BiruniOAuth2Client oAuth2Client = new BiruniOAuth2Client(null, null);

        assertEquals("biruni", oAuth2Client.getName());
    }

    @Test
    void getAccessToken() throws JsonProcessingException {
        ProviderProperties properties = buildProviderProperties();
        OAuth2TokenRequest tokenRequest = OAuth2TokenRequest.builder()
                .grantType(GrantType.CLIENT_CREDENTIALS)
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .scope(properties.getScope()).build();
        String expectedBody = objectMapper.writeValueAsString(tokenRequest);

        when(requestBuilder.buildRequestSpec(eq(TEST_TOKEN_URL), eq(HttpMethod.POST))).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.APPLICATION_JSON)).thenReturn(contentTypeSpec);
        when(contentTypeSpec.body(expectedBody)).thenReturn(contentTypeSpec);
        when(contentTypeSpec.exchange(any())).thenReturn(new Token(TEST_ACCESS_TOKEN, TEST_EXPIRES_IN, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN));

        BiruniOAuth2Client oAuth2Client = new BiruniOAuth2Client(objectMapper, requestBuilder);
        Token result = oAuth2Client.getAccessToken(properties);

        assertNotNull(result);
        assertEquals(TEST_ACCESS_TOKEN, result.accessToken());
        assertEquals(TEST_EXPIRES_IN, result.expiresIn());
        assertEquals(TEST_TOKEN_TYPE, result.tokenType());
        assertEquals(TEST_REFRESH_TOKEN, result.refreshToken());

        verify(requestBuilder).buildRequestSpec(TEST_TOKEN_URL, HttpMethod.POST);
        verify(requestBodySpec).contentType(MediaType.APPLICATION_JSON);
        verify(contentTypeSpec).body(expectedBody);
    }

    @Test
    void refreshAccessToken() throws JsonProcessingException {
        Token existingToken = new Token("old-token", 0, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);
        ProviderProperties properties = buildProviderProperties();
        OAuth2TokenRequest tokenRequest = OAuth2TokenRequest.builder()
                .grantType(GrantType.REFRESH_TOKEN)
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .refreshToken(existingToken.refreshToken()).build();
        String expectedBody = objectMapper.writeValueAsString(tokenRequest);

        when(requestBuilder.buildRequestSpec(eq(TEST_TOKEN_URL), eq(HttpMethod.POST))).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.APPLICATION_JSON)).thenReturn(contentTypeSpec);
        when(contentTypeSpec.body(expectedBody)).thenReturn(contentTypeSpec);
        when(contentTypeSpec.exchange(any())).thenReturn(new Token(TEST_ACCESS_TOKEN, TEST_EXPIRES_IN, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN));

        BiruniOAuth2Client client = new BiruniOAuth2Client(objectMapper, requestBuilder);

        Token token = client.refreshAccessToken(properties, existingToken);

        assertNotNull(token);
        assertEquals(TEST_ACCESS_TOKEN, token.accessToken());
        assertEquals(TEST_EXPIRES_IN, token.expiresIn());
        assertEquals(TEST_TOKEN_TYPE, token.tokenType());
        assertEquals(TEST_REFRESH_TOKEN, token.refreshToken());

        verify(requestBuilder).buildRequestSpec(TEST_TOKEN_URL, HttpMethod.POST);
        verify(requestBodySpec).contentType(MediaType.APPLICATION_JSON);
        verify(contentTypeSpec).body(expectedBody);
    }

    private ProviderProperties buildProviderProperties() {
        return ProviderProperties.builder()
                .tokenUrl(TEST_TOKEN_URL)
                .clientId(TEST_CLIENT_ID)
                .clientSecret(TEST_CLIENT_SECRET)
                .build();
    }

    @Test
    void sendTokenRequestWithException() {
        Object body = new Object() {
            @Override
            public String toString() {
                throw new RuntimeException("Can't serialize");
            }
        };

        when(requestBuilder.buildRequestSpec(eq(TEST_TOKEN_URL), eq(HttpMethod.POST))).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.APPLICATION_JSON)).thenReturn(contentTypeSpec);

        BiruniOAuth2Client client = new BiruniOAuth2Client(objectMapper, requestBuilder);
        RuntimeException result = assertThrows(RuntimeException.class, () ->
                ReflectionUtils.invokeMethod(
                        BiruniOAuth2Client.class.getDeclaredMethod("sendTokenRequest", String.class, Object.class),
                        client,
                        TEST_TOKEN_URL,
                        body));

        assertInstanceOf(JsonProcessingException.class, result.getCause());
    }

    @Test
    void parseToken() throws JsonProcessingException {
        Map<String, String> map = Map.of("access_token", TEST_ACCESS_TOKEN,
                "expires_in", String.valueOf(TEST_EXPIRES_IN),
                "token_type", TEST_TOKEN_TYPE,
                "refresh_token", TEST_REFRESH_TOKEN);

        byte[] bytes = objectMapper.writeValueAsString(map).getBytes();

        BiruniOAuth2Client oAuth2Client = new BiruniOAuth2Client(objectMapper, null);

        Token token = ReflectionTestUtils.invokeMethod(oAuth2Client, "parseToken", HttpStatusCode.valueOf(200), bytes);

        assertNotNull(token);
        assertNotNull(token);
        assertEquals(TEST_ACCESS_TOKEN, token.accessToken());
        assertEquals(TEST_EXPIRES_IN * 1000, token.expiresIn());
        assertEquals(TEST_TOKEN_TYPE, token.tokenType());
        assertEquals(TEST_REFRESH_TOKEN, token.refreshToken());
    }

    @Test
    void parseTokenWithException() throws JsonProcessingException {
        Random random = new Random();
        HttpStatusCode httpStatusCode = HttpStatusCode.valueOf(random.nextInt(300, 600));

        byte[] bytes = objectMapper.writeValueAsString("Test response").getBytes();

        BiruniOAuth2Client oAuth2Client = new BiruniOAuth2Client(objectMapper, null);

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(oAuth2Client, "parseToken", httpStatusCode, bytes));
    }
}