package uz.greenwhite.messagebroker.oauth2.client;

import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

public interface OAuth2Client {
    String getName();

    Token getAccessToken(ProviderProperties properties);

    Token refreshAccessToken(ProviderProperties properties, Token token);
}