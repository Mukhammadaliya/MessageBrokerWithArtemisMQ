package uz.greenwhite.messagebroker.oauth2;

import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;
import uz.greenwhite.messagebroker.oauth2.client.BiruniOAuth2Client;

import java.util.Map;
import java.util.List;
import java.util.HashMap;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class OAuth2ConfigTests {
    @InjectMocks
    private OAuth2Config oAuth2Config;

    private final Map<String, ProviderProperties> providers = new HashMap<>();

    private static final String TEST_PROVIDER = "provider1";
    private static final String TEST_PROVIDER_TYPE = "biruni";
    private static final String TEST_TOKEN_URL = "https://auth.example.com/token";
    private static final String TEST_CLIENT_ID = "test-client";
    private static final String TEST_CLIENT_SECRET = "test-secret";

    @BeforeEach
    void setUp() {
        ProviderProperties properties = ProviderProperties.builder()
                .type(TEST_PROVIDER_TYPE)
                .tokenUrl(TEST_TOKEN_URL)
                .clientId(TEST_CLIENT_ID)
                .clientSecret(TEST_CLIENT_SECRET)
                .build();
        providers.put(TEST_PROVIDER, properties);
        ReflectionTestUtils.setField(oAuth2Config, "providers", providers);
    }

    @Test
    void testInit() {
        BiruniOAuth2Client biruniOAuth2Client = mock(BiruniOAuth2Client.class);
        when(biruniOAuth2Client.getName()).thenReturn(TEST_PROVIDER_TYPE);
        ReflectionTestUtils.setField(oAuth2Config, "oAuth2Clients", List.of(biruniOAuth2Client));

        ReflectionTestUtils.invokeMethod(oAuth2Config, "init");

        assertEquals(List.of(TEST_PROVIDER_TYPE), oAuth2Config.getOAuth2ClientNames());
        assertEquals(Map.of(TEST_PROVIDER, TEST_PROVIDER_TYPE), oAuth2Config.getProviderTypeMap());
    }

    @Test
    void testInitWithException() {
        ProviderProperties provider = new ProviderProperties();
        provider.setType("invalid");

        ReflectionTestUtils.setField(oAuth2Config, "providers", Map.of(TEST_PROVIDER, provider));
        BiruniOAuth2Client biruniOAuth2Client = mock(BiruniOAuth2Client.class);
        when(biruniOAuth2Client.getName()).thenReturn(TEST_PROVIDER_TYPE);
        ReflectionTestUtils.setField(oAuth2Config, "oAuth2Clients", List.of(biruniOAuth2Client));

        RuntimeException exception = assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(oAuth2Config, "init"));

        assertEquals("Invalid provider type", exception.getMessage());
    }

    @Test
    void initEmpty() {
        ReflectionTestUtils.setField(oAuth2Config, "providers", null);
        BiruniOAuth2Client biruniOAuth2Client = mock(BiruniOAuth2Client.class);
        when(biruniOAuth2Client.getName()).thenReturn(TEST_PROVIDER_TYPE);
        ReflectionTestUtils.setField(oAuth2Config, "oAuth2Clients", List.of(biruniOAuth2Client));

        ReflectionTestUtils.invokeMethod(oAuth2Config, "init");

        assertEquals(List.of(TEST_PROVIDER_TYPE), oAuth2Config.getOAuth2ClientNames());
        assertNull(oAuth2Config.getProviderTypeMap());
    }

    @Test
    void testGetProviderPropertiesExistingProvider() {
        ProviderProperties result = oAuth2Config.getProviderProperties(TEST_PROVIDER);

        assertNotNull(result);
        assertEquals(TEST_PROVIDER_TYPE, result.getType());
        assertEquals(TEST_TOKEN_URL, result.getTokenUrl());
        assertEquals(TEST_CLIENT_ID, result.getClientId());
        assertEquals(TEST_CLIENT_SECRET, result.getClientSecret());
    }

    @Test
    void testGetProviderPropertiesNonExistingProvider() {
        ProviderProperties unknownProps = oAuth2Config.getProviderProperties("unknown");
        assertNull(unknownProps);
    }
}