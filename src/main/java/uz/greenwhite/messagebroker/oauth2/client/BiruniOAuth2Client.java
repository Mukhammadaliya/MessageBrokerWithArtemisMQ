package uz.greenwhite.messagebroker.oauth2.client;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import uz.greenwhite.messagebroker.oauth2.GrantType;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.components.RequestBuilder;
import uz.greenwhite.messagebroker.oauth2.model.OAuth2TokenRequest;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public final class BiruniOAuth2Client implements OAuth2Client {
    private final ObjectMapper objectMapper;
    private final RequestBuilder requestBuilder;

    private static final String NAME = "biruni";

    @Override
    public String getName() {
        return NAME;
    }

    @Override
    public Token getAccessToken(ProviderProperties properties) {
        OAuth2TokenRequest body = OAuth2TokenRequest.builder()
                .grantType(GrantType.CLIENT_CREDENTIALS)
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .scope(properties.getScope()).build();

        return sendTokenRequest(properties.getTokenUrl(), body);
    }

    @Override
    public Token refreshAccessToken(ProviderProperties properties, Token token) {
        OAuth2TokenRequest body = OAuth2TokenRequest.builder()
                .grantType(GrantType.REFRESH_TOKEN)
                .clientId(properties.getClientId())
                .clientSecret(properties.getClientSecret())
                .refreshToken(token.refreshToken()).build();

        return sendTokenRequest(properties.getTokenUrl(), body);
    }

    private Token sendTokenRequest(String tokenUrl, Object body) {
        try {
            return requestBuilder.buildRequestSpec(tokenUrl, HttpMethod.POST)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .exchange((request, response) -> parseToken(response.getStatusCode(), response.getBody().readAllBytes()));
        } catch (JsonProcessingException e) {
            log.error("Exception while json processing: {}", e.getMessage());
            throw new RuntimeException(e);
        }
    }

    private Token parseToken(HttpStatusCode statusCode, byte[] bytes) throws IOException {
        if (!statusCode.is2xxSuccessful()) {
            String errorMessage = String.format("Failed to get oauth2 token. Status code %s, Error message %s", statusCode, new String(bytes));
            throw new RuntimeException(errorMessage);
        }

        var json = objectMapper.readTree(bytes);

        return new Token(
                json.get("access_token").asText(),
                json.get("expires_in").asLong() * 1000,
                json.get("token_type").asText(),
                json.get("refresh_token").asText());
    }
}