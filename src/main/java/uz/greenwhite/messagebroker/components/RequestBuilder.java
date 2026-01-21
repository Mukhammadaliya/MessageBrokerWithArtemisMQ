package uz.greenwhite.messagebroker.components;

import jakarta.annotation.Nullable;
import jakarta.annotation.PreDestroy;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import uz.greenwhite.messagebroker.config.ApplicationConfig;

import java.util.Map;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RequestBuilder {
    private final JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
    private final ConcurrentHashMap<String, RestClient> clientCache = new ConcurrentHashMap<>();

    public RequestBuilder(ApplicationConfig config) {
        requestFactory.setReadTimeout(Duration.ofSeconds(config.getConnectionTimeout()));
    }

    public RestClient.RequestBodySpec buildRequestSpec(String baseUrl, String uri, HttpMethod method) {
        return buildRequestSpec(baseUrl, uri, method, null, null);
    }

    public RestClient.RequestBodySpec buildRequestSpec(String url, HttpMethod method) {
        return buildRequestSpec("", url, method, null, null);
    }

    public RestClient.RequestBodySpec buildRequestSpec(String baseUrl, String uri, HttpMethod method, @Nullable Map<String, String> headers, @Nullable Object body) {
        RestClient restClient = getOrCreateRestClient(baseUrl);

        var spec = restClient
                .method(method)
                .uri(uri);

        if (headers != null)
            spec = spec.headers(httpHeaders -> headers.forEach(httpHeaders::add));

        if (body != null)
            spec = spec.body(body);

        return spec;
    }

    public RestClient getOrCreateRestClient(String baseUrl) {
        return clientCache.computeIfAbsent(baseUrl, this::createRestClient);
    }

    private RestClient createRestClient(String baseUrl) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @PreDestroy
    public void cleanup() {
        clientCache.clear();
    }
}
