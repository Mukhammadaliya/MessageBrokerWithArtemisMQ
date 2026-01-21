package uz.greenwhite.messagebroker.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.artemis.producer.v1.general.MessageProducer;
import uz.greenwhite.messagebroker.service.AuthenticationService;
import uz.greenwhite.messagebroker.service.MessageTrackingService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/artemis/api/v1/queue")
@RequiredArgsConstructor
@Slf4j
public class ProducerController {
    private final AuthenticationService authenticationService;
    private final MessageProducer producerService;
    private final MessageTrackingService messageTrackingService;
    private final ObjectMapper objectMapper;
    private final ApplicationConfig config;

    @RequestMapping(value = "/**", method = {RequestMethod.POST, RequestMethod.GET})
    public ResponseEntity<?> sendMessage(HttpServletRequest request) {
        authenticationService.checkRouteAccessSendMessage(request);

        var messageDetails = switch (request.getHeader("BiruniUpload")) {
            case "param" -> producerService.sendMediaParam((MultipartHttpServletRequest) request);
            case "alone" -> producerService.sendMediaAlone(request);
            case null -> producerService.sendMessage(request);
            default ->
                    throw new HttpClientErrorException(HttpStatus.BAD_REQUEST, "Invalid value for BiruniUpload header");
        };

        var acceptedResponse = ProducerResponse.builder()
                .requestId(messageDetails.id())
                .status(MessageStatus.ACCEPTED)
                .statusUrl("/artemis/api/v1/queue/status/" + messageDetails.id())
                .completionTime(messageDetails.completionTime())
                .build();

        return new ResponseEntity<>(acceptedResponse, HttpStatus.ACCEPTED);
    }

    @GetMapping("/status/{id}")
    public ResponseEntity<?> getStatus(@PathVariable String id) throws IOException {
        var info = messageTrackingService.getGeneralMessage(id);

        if (info == null)
            return ResponseEntity.notFound().build();

        var responseBuilder = ProducerResponse.builder().status(info.getStatus());

        if (info.getStatus() == MessageStatus.COMPLETED) {
            var infoResponse = info.getResponse();

            responseBuilder.resultStatusCode(infoResponse.getStatus());

            // If response is less than 10KB, return it as a string
            if (infoResponse.getBody().length < config.getResponseThresholdSize()) {
                var mediaType = MediaType.valueOf(infoResponse.getContentType());

                responseBuilder.resultContentType(infoResponse.getContentType());

                if (mediaType.isCompatibleWith(MediaType.APPLICATION_JSON)) {
                    responseBuilder.result(objectMapper.readTree(infoResponse.getBody()));
                } else if (mediaType.isCompatibleWith(MediaType.TEXT_PLAIN)) {
                    responseBuilder.result(new String(infoResponse.getBody(), StandardCharsets.UTF_8));
                } else {
                    responseBuilder.resultUrl("/artemis/api/v1/queue/result/" + id);
                }
            } else responseBuilder.resultUrl("/artemis/api/v1/queue/result/" + id);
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
                    .contentType(MediaType.valueOf(infoResponse.getContentType()))
                    .contentLength(infoResponse.getBody().length)
                    .body(infoResponse.getBody());
        } else if (info.getStatus() == MessageStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(info.getErrorMessage());
        } else
            return ResponseEntity.status(HttpStatus.ACCEPTED).body("Request is still processing");
    }
}