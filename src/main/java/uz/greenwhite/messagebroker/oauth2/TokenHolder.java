package uz.greenwhite.messagebroker.oauth2;

import lombok.RequiredArgsConstructor;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.oauth2.client.OAuth2Client;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

@RequiredArgsConstructor
public class TokenHolder {
    private final ProviderProperties properties;
    private final OAuth2Client client;
    private volatile Token token;

    public Token getToken() {
        if (token == null || token.isExpired()) {
            synchronized (this) {
                if (token == null) {
                    token = client.getAccessToken(properties);
                } else if (token.isExpired()) {
                    token = client.refreshAccessToken(properties, token);
                }
            }
        }
        return token;
    }
}