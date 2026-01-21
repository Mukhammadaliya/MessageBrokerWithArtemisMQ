package uz.greenwhite.messagebroker.oauth2;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;
import uz.greenwhite.messagebroker.oauth2.client.BiruniOAuth2Client;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

@ExtendWith(MockitoExtension.class)
public class OAuth2ProviderServiceTests {
    @Mock
    private OAuth2Config properties;
    @Mock
    private BiruniOAuth2Client oAuth2Client;

    private OAuth2ProviderService oauth2ProviderService;
    private ProviderProperties providerProps;

    private static final String TEST_PROVIDER = "provider";
    private static final String TEST_PROVIDER_TYPE = "biruni";
    private static final String TEST_ACCESS_TOKEN = "test-access-token";
    private static final String TEST_REFRESH_TOKEN = "test-refresh-token";
    private static final String TEST_TOKEN_TYPE = "Bearer";
    private static final int TIMEOUT_SECONDS = 5;

    @BeforeEach
    void setUp() {
        when(oAuth2Client.getName()).thenReturn(TEST_PROVIDER_TYPE);
        oauth2ProviderService = new OAuth2ProviderService(properties, List.of(oAuth2Client));

        providerProps = ProviderProperties.builder()
                .type(TEST_PROVIDER_TYPE)
                .build();
    }

    @Test
    void shouldGetAndCacheToken() {
        Token token = getActiveToken();

        when(properties.getProviderProperties(TEST_PROVIDER)).thenReturn(providerProps);
        when(oAuth2Client.getAccessToken(providerProps)).thenReturn(token);

        Token result1 = oauth2ProviderService.getToken(TEST_PROVIDER);
        assertThat(result1).isEqualTo(token);

        Token result2 = oauth2ProviderService.getToken(TEST_PROVIDER);
        assertThat(result2).isEqualTo(token);
    }

    @Test
    void shouldRefreshExpiredToken() {
        Token oldToken = getExpiredToken();
        Token newToken = getActiveToken();

        when(properties.getProviderProperties(TEST_PROVIDER)).thenReturn(providerProps);
        when(oAuth2Client.getAccessToken(providerProps)).thenReturn(oldToken);
        when(oAuth2Client.refreshAccessToken(providerProps, oldToken)).thenReturn(newToken);

        Token token = oauth2ProviderService.getToken(TEST_PROVIDER);
        assertThat(token).isEqualTo(oldToken);

        Token result = oauth2ProviderService.getToken(TEST_PROVIDER);
        assertThat(result).isEqualTo(newToken);

        verify(oAuth2Client, times(1)).refreshAccessToken(any(), any());
    }

    @Test
    void shouldHandleConcurrentTokenRefresh() throws InterruptedException {
        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);

        Token expiredToken = getExpiredToken();
        Token newToken = getActiveToken();

        when(properties.getProviderProperties(TEST_PROVIDER)).thenReturn(providerProps);
        when(oAuth2Client.getAccessToken(providerProps)).thenReturn(expiredToken);
        when(oAuth2Client.refreshAccessToken(providerProps, expiredToken)).thenReturn(newToken);

        oauth2ProviderService.getToken(TEST_PROVIDER);

        try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    try {
                        latch.countDown();
                        latch.await();
                        oauth2ProviderService.getToken(TEST_PROVIDER);
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                });
            }

            executor.shutdown();
            boolean completed = executor.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertTrue(completed, "Concurrent test did not complete in time");
        }

        verify(oAuth2Client, times(1)).getAccessToken(any());
        verify(oAuth2Client, times(1)).refreshAccessToken(any(), any());
    }

    private Token getActiveToken() {
        return new Token(TEST_ACCESS_TOKEN, 36000L, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);
    }

    private Token getExpiredToken() {
        return new Token(TEST_ACCESS_TOKEN, 0L, TEST_TOKEN_TYPE, TEST_REFRESH_TOKEN);
    }
}