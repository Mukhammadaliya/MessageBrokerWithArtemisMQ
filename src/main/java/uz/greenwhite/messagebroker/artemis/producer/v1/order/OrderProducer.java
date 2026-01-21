package uz.greenwhite.messagebroker.artemis.producer.v1.order;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import uz.greenwhite.messagebroker.util.HttpUtil;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageDetails;
import uz.greenwhite.messagebroker.model.api.v1.order.broker.OrderMessage;
import uz.greenwhite.messagebroker.service.MessageTrackingService;

import java.io.IOException;

@Component
@Slf4j
@RequiredArgsConstructor
public class OrderProducer {
    private final ApplicationConfig config;
    private final ArtemisClient artemisClient;
    private final MessageTrackingService messageTrackingService;

    public MessageDetails send(HttpServletRequest request) {
        try {
            // Create new request, save it to database, and return its ID
            var messageId = messageTrackingService.createRequest(request.getHeader("x-callback-url"));

            OrderMessage message = OrderMessage.builder()
                    .id(messageId)
                    .headers(HttpUtil.headersToMap(request, config.getAllowedHeaders()))
                    .requestURI(request.getHeader("x-integration-redirect-url") + request.getHeader("x-request-route-uri"))
                    .body(request.getInputStream().readAllBytes())
                    .build();

            Long completionTime = artemisClient.sendOrderMessage(message);

            return new MessageDetails(messageId, completionTime);
        } catch (IOException e) {
            log.error("Failed to read request body", e);
            throw new RuntimeException("Failed to read request body");
        }
    }
}
