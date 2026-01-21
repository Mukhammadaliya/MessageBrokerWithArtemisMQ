package uz.greenwhite.messagebroker.oauth2;

import lombok.Data;
import lombok.Getter;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.ConfigurationProperties;
import uz.greenwhite.messagebroker.oauth2.client.OAuth2Client;
import uz.greenwhite.messagebroker.oauth2.model.ProviderProperties;

import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

@Data
@Configuration
@ConfigurationProperties(prefix = "oauth2", ignoreInvalidFields = true)
public class OAuth2Config {
    private Map<String, ProviderProperties> providers;

    @Autowired
    private List<OAuth2Client> oAuth2Clients;
    @Getter
    private List<String> oAuth2ClientNames;
    @Getter
    private Map<String, String> providerTypeMap;

    @PostConstruct
    private void init() {
        oAuth2ClientNames = oAuth2Clients.stream().map(OAuth2Client::getName).toList();

        if (providers == null) return;

        providerTypeMap = providers.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().getType()));

        providerTypeMap.forEach((providerName, type) -> {
            if (!oAuth2ClientNames.contains(type)) {
                throw new RuntimeException("Invalid provider type");
            }
        });
    }

    public ProviderProperties getProviderProperties(String name) {
        return providers.get(name);
    }
}