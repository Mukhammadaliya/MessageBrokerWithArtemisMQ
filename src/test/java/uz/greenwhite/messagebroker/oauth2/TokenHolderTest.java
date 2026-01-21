package uz.greenwhite.messagebroker.oauth2;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;
import uz.greenwhite.messagebroker.oauth2.client.BiruniOAuth2Client;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class TokenHolderTest {
    @Mock
    private ProviderProperties properties;

    @Mock
    private BiruniOAuth2Client client;

    private TokenHolder tokenHolder;

    private static final String TEST_TOKEN = "test-token";
    private static final String NEW_TOKEN = "new-token";
    private static final String BEARER = "Bearer";
    private static final String REFRESH_TOKEN = "refresh-token";
    private static final int VALID_EXPIRY = 36000;
    private static final int EXPIRED = -1;
    private static final int THREAD_COUNT = 10;
    private static final int TIMEOUT_SECONDS = 5;

    @BeforeEach
    void setUp() {
        tokenHolder = new TokenHolder(properties, client);
    }

    @Test
    void shouldGetNewTokenWhenTokenIsNull() {
        var expectedToken = createToken(TEST_TOKEN, VALID_EXPIRY);
        when(client.getAccessToken(properties)).thenReturn(expectedToken);

        var actualToken = tokenHolder.getToken();

        assertNotNull(actualToken);
        assertEquals(expectedToken, actualToken);
        verify(client).getAccessToken(properties);
        verify(client, never()).refreshAccessToken(any(), any());
    }

    @Test
    void shouldReuseTokenWhenNotExpired() {
        var validToken = createToken(TEST_TOKEN, VALID_EXPIRY);
        when(client.getAccessToken(properties)).thenReturn(validToken);

        var firstToken = tokenHolder.getToken();
        var secondToken = tokenHolder.getToken();

        assertNotNull(secondToken);
        assertSame(firstToken, secondToken);
        verify(client, times(1)).getAccessToken(properties);
        verify(client, never()).refreshAccessToken(any(), any());
    }

    @Test
    void shouldRefreshTokenWhenExpired() {
        var expiredToken = createToken(TEST_TOKEN, EXPIRED);
        var newToken = createToken(NEW_TOKEN, VALID_EXPIRY);

        when(client.getAccessToken(properties)).thenReturn(expiredToken);
        when(client.refreshAccessToken(properties, expiredToken)).thenReturn(newToken);

        var firstToken = tokenHolder.getToken();
        var secondToken = tokenHolder.getToken();

        assertNotNull(secondToken);
        assertNotSame(firstToken, secondToken);
        assertEquals(newToken, secondToken);
        verify(client).getAccessToken(properties);
        verify(client).refreshAccessToken(properties, expiredToken);
    }

    @Test
    void shouldHandleConcurrentAccessCorrectly() throws InterruptedException {
        var initialToken = createToken(TEST_TOKEN, VALID_EXPIRY);
        when(client.getAccessToken(properties)).thenReturn(initialToken);
        Token[] results = new Token[THREAD_COUNT];

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < THREAD_COUNT; i++) {
                final int index = i;
                executor.submit(() -> results[index] = tokenHolder.getToken());
            }

            executor.shutdown();
            boolean completed = executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertTrue(completed, "Concurrent test did not complete in time");

            Token firstToken = results[0];
            assertNotNull(firstToken, "First token should not be null");

            for (int i = 1; i < THREAD_COUNT; i++) {
                assertNotNull(results[i], "Token " + i + " should not be null");
                assertSame(firstToken, results[i], "All threads should get the same token instance (thread " + i + " got a different token)");
            }
        }

        verify(client, times(1)).getAccessToken(properties);
        verify(client, never()).refreshAccessToken(any(), any());
    }

    private Token createToken(String accessToken, int expiresIn) {
        return new Token(accessToken, expiresIn, BEARER, REFRESH_TOKEN);
    }
}