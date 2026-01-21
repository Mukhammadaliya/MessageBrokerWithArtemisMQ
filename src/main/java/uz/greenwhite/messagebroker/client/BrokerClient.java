package uz.greenwhite.messagebroker.client;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.components.RequestBuilder;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.RequestSendMessage;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseLoadMessage;

import java.util.Objects;

@Component
@RequiredArgsConstructor
public class BrokerClient {
    private final RequestBuilder requestBuilder;

    public Response sendRequest(RequestSendMessage message) {
        String uri = message.getUri();
        if (message.getParams() != null)
            uri += message.getParams();

        var requestSpec = requestBuilder.buildRequestSpec(message.getBaseUrl(), uri, HttpMethod.valueOf(message.getMethod()), message.getHeaders(), message.getBody());
        return exchange(requestSpec);
    }

    public Response getStatus(ResponseLoadMessage message) {
        var requestSpec = requestBuilder.buildRequestSpec(message.getBaseUrl(), message.getStatusUri(), HttpMethod.GET);
        return exchange(requestSpec);
    }

    public Response getResult(String baseUrl, String resultUri) {
        var requestSpec = requestBuilder.buildRequestSpec(baseUrl, resultUri, HttpMethod.GET);
        return exchange(requestSpec);
    }

    public Response getResult(String resultUrl) {
        var requestSpec = requestBuilder.buildRequestSpec(resultUrl, HttpMethod.GET);
        return exchange(requestSpec);
    }

    private Response exchange(RestClient.RequestBodySpec requestSpec) {
        return requestSpec.exchange((request, response) -> Response.builder()
                .status(response.getStatusCode().value())
                .contentType(Objects.requireNonNull(response.getHeaders().getContentType()).toString())
                .body(response.getBody().readAllBytes())
                .build());
    }
}
