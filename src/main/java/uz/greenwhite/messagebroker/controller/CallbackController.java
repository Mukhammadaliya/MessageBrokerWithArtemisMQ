package uz.greenwhite.messagebroker.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.greenwhite.messagebroker.service.CallbackService;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;

@RestController
@RequestMapping("/artemis/api/v1/callback")
@RequiredArgsConstructor
public class CallbackController {
    private final CallbackService callbackService;

    @PostMapping
    public void handleCallback(@RequestBody ProducerResponse<Object> producerResponse) {
        callbackService.handleCallback(producerResponse);
    }
}
