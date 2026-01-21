package uz.greenwhite.messagebroker.controller;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.greenwhite.messagebroker.service.CallbackService;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;

import java.util.Map;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
public class CallbackControllerTests {
    @Mock
    private CallbackService callbackService;
    @InjectMocks
    private CallbackController callbackController;

    private ProducerResponse<Object> producerResponse;

    @BeforeEach
    void setUp() {
        producerResponse = ProducerResponse.builder()
                .requestId("test-request-id")
                .status(MessageStatus.COMPLETED)
                .resultStatusCode(200)
                .resultContentType("application/json")
                .result(Map.of("key", "value"))
                .build();
    }

    @Test
    void handleCallback() {
        callbackController.handleCallback(producerResponse);

        verify(callbackService, times(1)).handleCallback(producerResponse);
    }

    @Test
    void handleCallbackWithException() {
        doThrow(new RuntimeException("Test exception"))
                .when(callbackService).handleCallback(any());

        assertThrows(RuntimeException.class, () -> callbackController.handleCallback(producerResponse));

        verify(callbackService, times(1)).handleCallback(producerResponse);
    }
}