package uz.greenwhite.messagebroker.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import jakarta.servlet.http.HttpServletRequest;
import uz.greenwhite.messagebroker.util.HttpUtil;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.exp.AuthenticationException;

import java.util.Map;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final BiruniClient biruniClient;
    private final ApplicationConfig config;

    public void checkRouteAccessSendMessage(HttpServletRequest request) {
        String requestRouteUri = request.getRequestURI().replaceFirst("/artemis/api/v1/queue/b", "");

        Map<String, String> headers = HttpUtil.headersToMap(request, config.getAuthenticationHeaders());

        checkRouteAccess(config.getRedirectUrl(), requestRouteUri, headers);
    }

    public void checkRouteAccessCreateOrder(HttpServletRequest request) {
        String requestRouteUri = request.getHeader("x-request-route-uri").replaceFirst("/b", "");

        Map<String, String> headers = HttpUtil.headersToMap(request, config.getAuthenticationHeaders());

        checkRouteAccess(request.getHeader("x-integration-redirect-url"), requestRouteUri, headers);
    }

    private void checkRouteAccess(String baseUrl, String routeUri, Map<String, String> headers) {
        Map<String, String> body = Map.of("route_uri", routeUri);

        Response response = biruniClient.checkRouteAccess(baseUrl, headers, body);

        // TODO: Remove 404 check once Biruni v8 integration is complete
        if (response.getStatus() != 200 && response.getStatus() != 404) {
            throw new AuthenticationException(new String(response.getBody(), StandardCharsets.UTF_8));
        }
    }
}