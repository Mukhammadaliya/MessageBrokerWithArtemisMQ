package uz.greenwhite.messagebroker.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import uz.greenwhite.messagebroker.util.AuthUtil;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponseSave;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;

import java.util.Map;
import java.util.List;
import java.util.Arrays;
import java.util.Objects;
import java.time.Duration;

@Component
@Slf4j
public class BiruniClient {
    private final RestClient restClient;
    private final ApplicationConfig config;

    public BiruniClient(ApplicationConfig config) {
        if (config.getRedirectUrl().isBlank())
            throw new IllegalArgumentException("Redirect URL is required");

        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(config.getConnectionTimeout()));

        this.restClient = RestClient.builder()
                .baseUrl(config.getRedirectUrl().replaceAll("/$", ""))
                .requestFactory(factory)
                .messageConverters(converters -> {
                    MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
                    converter.setSupportedMediaTypes(Arrays.asList(
                            MediaType.APPLICATION_JSON,
                            MediaType.TEXT_PLAIN
                    ));
                    converters.add(converter);
                })
                .build();
        this.config = config;
    }

    public Response makeSimpleRequest(SimpleMessage message) {
        try {
            if (message.getRequestMethod().equals("POST")) {
                return restClient.post()
                        .uri(uriBuilder -> {
                            var builder = uriBuilder
                                    .path(message.getRequestURI().replaceFirst("/artemis/api/v1/queue", ""));

                            if (message.getParameters() != null)
                                message.getParameters().forEach(builder::queryParam);

                            return builder.build();
                        })
                        .headers(httpHeaders -> message.getHeaders().forEach(httpHeaders::add))
                        .body(message.getBody())
                        .exchange((request, response) -> Response.builder()
                                .status(response.getStatusCode().value())
                                .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                                .body(response.getBody().readAllBytes())
                                .build());
            } else {
                return restClient.get()
                        .uri(uriBuilder -> {
                            var builder = uriBuilder
                                    .path(message.getRequestURI().replaceFirst("/artemis/api/v1/queue", ""));

                            if (message.getParameters() != null)
                                message.getParameters().forEach(builder::queryParam);

                            return builder.build();
                        })
                        .headers(httpHeaders -> message.getHeaders().forEach(httpHeaders::add))
                        .exchange((request, response) -> Response.builder()
                                .status(response.getStatusCode().value())
                                .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                                .body(response.getBody().readAllBytes())
                                .build());
            }
        } catch (Exception e) {
            log.error("Error making request to server", e);
            throw new RuntimeException("Error making request to server", e);
        }
    }

    public Response makeMediaRequest(MediaUploadMessage message) {
        try {
            if (message.getFiles() != null) {
                String uri = message.getRequestURI().replaceFirst("/artemis/api/v1/queue", "");
                return makeRequest(HttpMethod.POST, uri, message.getHeaders(), message.getParams());
            }

            MultipartBodyBuilder bodyBuilder = new MultipartBodyBuilder();

            message.getParameters().forEach((s, strings) -> {
                for (String string : strings) {
                    bodyBuilder.part(s, string).contentType(MediaType.TEXT_PLAIN);
                }
            });

            message.getFormData().forEach((s, fileData) -> bodyBuilder.part(s, fileData.getFileContent(), MediaType.valueOf(fileData.getContentType())).filename(fileData.getFileName()));

            return restClient.post()
                    .uri(message.getRequestURI().replaceFirst("/artemis/api/v1/queue", ""))
                    .headers(httpHeaders -> message.getHeaders().forEach(httpHeaders::add))
                    .body(bodyBuilder.build())
                    .exchange((request, response) -> Response.builder()
                            .status(response.getStatusCode().value())
                            .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                            .body(response.getBody().readAllBytes())
                            .build());
        } catch (Exception e) {
            log.error("Error making request to server", e);
            throw new RuntimeException("Error making request to server", e);
        }
    }

    public Response makeOrderRequest(OrderMessage message) {
        try {
            return restClient.post()
                    .uri(message.getRequestURI())
                    .headers(httpHeaders -> message.getHeaders().forEach(httpHeaders::add))
                    .body(message.getBody())
                    .exchange((request, response) -> Response.builder()
                            .status(response.getStatusCode().value())
                            .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                            .body(response.getBody().readAllBytes())
                            .build());
        } catch (Exception e) {
            log.error("Error making request to server", e);
            throw new RuntimeException("Error making request to server", e);
        }
    }

    public Response checkRouteAccess(String baseUrl, Map<String, String> headers, Map<String, String> body) {
        return makeRequest(HttpMethod.POST, baseUrl + config.getCheckRouteAccessUri(), headers, body);
    }

    public List<Request> pullRequests() {
        return restClient.get()
                .uri(config.getRedirectUrl() + config.getRequestPullUri())
                .header(HttpHeaders.AUTHORIZATION, AuthUtil.generateBasicAuth(config.getUsername(), config.getPassword()))
                .retrieve()
                .toEntity(new ParameterizedTypeReference<List<Request>>() {})
                .getBody();
    }

    public Response saveResponse(List<RequestResponseSave<?>> body) {
        Map<String, String> headers = Map.of(HttpHeaders.AUTHORIZATION, AuthUtil.generateBasicAuth(config.getUsername(), config.getPassword()));

        return makeRequest(HttpMethod.POST, config.getRedirectUrl() + config.getResponseSaveUri(), headers, body);
    }

    private Response makeRequest(HttpMethod method, String uri, Map<String, String> headers, Object body) {
        try {
            var requestBuilder = restClient.method(method)
                    .uri(uri)
                    .headers(httpHeaders -> headers.forEach(httpHeaders::add));

            if (method != HttpMethod.GET) {
                requestBuilder.body(body);
            }

            return requestBuilder.exchange((request, response) -> Response.builder()
                    .status(response.getStatusCode().value())
                    .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                    .body(response.getBody().readAllBytes())
                    .build());
        } catch (Exception e) {
            log.error("Error making request to server", e);
            throw new RuntimeException("Error making request to server", e);
        }
    }
}
