package uz.greenwhite.messagebroker.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.artemis.producer.v1.order.OrderProducer;
import uz.greenwhite.messagebroker.service.AuthenticationService;
import uz.greenwhite.messagebroker.service.MessageTrackingService;

@Deprecated(forRemoval = true)
@RestController
@RequestMapping("/artemis/api/v1/s24/integration")
@RequiredArgsConstructor
public class IntegrationController {
    private final AuthenticationService authenticationService;
    private final MessageTrackingService messageTrackingService;
    private final OrderProducer orderProducer;

    @PostMapping
    public ResponseEntity<?> produce(HttpServletRequest request) {
        authenticationService.checkRouteAccessCreateOrder(request);

        var messageDetails = orderProducer.send(request);

        var response = ProducerResponse.builder()
                .requestId(messageDetails.id())
                .status(MessageStatus.ACCEPTED)
                .statusUrl("/artemis/api/v1/s24/integration/status/" + messageDetails.id())
                .completionTime(messageDetails.completionTime())
                .build();

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("Warning", "This API is deprecated.")
                .body(response);
    }

    @GetMapping("/status/{id}")
    public ResponseEntity<?> getStatus(@PathVariable String id) {
        var info = messageTrackingService.getGeneralMessage(id);

        if (info == null)
            return ResponseEntity.notFound().build();

        var responseBuilder = ProducerResponse.builder().status(info.getStatus());

        if (info.getStatus() == MessageStatus.COMPLETED) {
            var infoResponse = info.getResponse();
            responseBuilder.resultStatusCode(infoResponse.getStatus());
            responseBuilder.resultUrl("/artemis/api/v1/s24/integration/result/" + id);
        } else if (info.getStatus() == MessageStatus.FAILED) {
            responseBuilder.errorMessage(info.getErrorMessage());
        }

        return ResponseEntity.ok(responseBuilder.build());
    }

    @GetMapping("/result/{id}")
    public ResponseEntity<?> getResult(@PathVariable String id) {
        var info = messageTrackingService.getGeneralMessage(id);

        if (info == null)
            return ResponseEntity.notFound().build();

        if (info.getStatus() == MessageStatus.COMPLETED) {
            var infoResponse = info.getResponse();

            return ResponseEntity.status(infoResponse.getStatus())
                    .header("Warning", "This API is deprecated.")
                    .contentType(MediaType.valueOf(infoResponse.getContentType()))
                    .contentLength(infoResponse.getBody().length)
                    .body(infoResponse.getBody());
        } else if (info.getStatus() == MessageStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .header("Warning", "This API is deprecated.")
                    .body(info.getErrorMessage());
        } else
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .header("Warning", "This API is deprecated.")
                    .body("Request is still processing");
    }
}
