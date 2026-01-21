package uz.greenwhite.messagebroker.oauth2;

import lombok.Getter;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.oauth2.model.Token;
import uz.greenwhite.messagebroker.oauth2.client.OAuth2Client;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OAuth2ProviderService {
    private final OAuth2Config oAuth2Config;
    private final Map<String, OAuth2Client> oAuth2ClientMap;
    private final Map<String, TokenHolder> tokenHolders = new ConcurrentHashMap<>();

    @Getter
    private final Map<String, Object> information = new HashMap<>();

    public OAuth2ProviderService(OAuth2Config oAuth2Config, List<OAuth2Client> oAuth2Clients) {
        this.oAuth2Config = oAuth2Config;
        this.oAuth2ClientMap = oAuth2Clients.stream()
                .collect(Collectors.toMap(OAuth2Client::getName, client -> client));

        this.information.put("providers", getFilteredProviders(oAuth2Config.getProviders()));
        this.information.put("types", oAuth2Config.getOAuth2ClientNames());
    }

    private Object getFilteredProviders(Map<String, ProviderProperties> providers) {
        if (providers == null || providers.isEmpty()) {
            return null;
        }
        return providers.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey,
                        entry -> Map.of(
                                "type", entry.getValue().getType(),
                                "tokenUrl", entry.getValue().getTokenUrl(),
                                "scope", entry.getValue().getScope())));
    }

    public Token getToken(String providerName) {
        ProviderProperties providerProperties = oAuth2Config.getProviderProperties(providerName);
        OAuth2Client oAuth2Client = oAuth2ClientMap.get(providerProperties.getType());

        return tokenHolders.computeIfAbsent(providerName, k -> new TokenHolder(providerProperties, oAuth2Client))
                .getToken();
    }
}
