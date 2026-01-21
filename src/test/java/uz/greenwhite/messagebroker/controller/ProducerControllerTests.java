package uz.greenwhite.messagebroker.controller;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.MessageDetails;
import uz.greenwhite.messagebroker.service.AuthenticationService;
import uz.greenwhite.messagebroker.service.MessageTrackingService;
import uz.greenwhite.messagebroker.model.api.v1.general.ProducerResponse;
import uz.greenwhite.messagebroker.artemis.producer.v1.general.MessageProducer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class ProducerControllerTests {
    @Mock
    private AuthenticationService authenticationService;
    @Mock
    private MessageProducer messageProducer;
    @Mock
    private MessageTrackingService messageTrackingService;
    @Mock
    private ApplicationConfig config;

    private ProducerController producerController;

    private static final String BIRUNI_UPLOAD = "BiruniUpload";
    private static final String PARAM = "param";
    private static final String ALONE = "alone";
    private static final String TEST_JSON_BODY = "{\"key\":\"value\"}";
    private static final String TEST_BODY = "test-response-body";
    private static final String TEST_MESSAGE_ID = "test-id";
    private static final String STATUS_URL = "/artemis/api/v1/queue/status/";
    private static final String RESULT_URL = "/artemis/api/v1/queue/result/";

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        producerController = new ProducerController(authenticationService, messageProducer, messageTrackingService, objectMapper, config);
    }

    @Test
    void sendMediaParamMessage() {
        var messageDetails = createMessageDetails();
        var request = createMultipartRequest(PARAM);

        when(messageProducer.sendMediaParam(request)).thenReturn(messageDetails);

        ResponseEntity<?> result = producerController.sendMessage(request);

        assertNotNull(result);
        assertEquals(HttpStatus.ACCEPTED, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(messageDetails.id(), producerResponse.getRequestId());
        assertEquals(MessageStatus.ACCEPTED, producerResponse.getStatus());
        assertEquals(STATUS_URL + messageDetails.id(), producerResponse.getStatusUrl());
        assertEquals(messageDetails.completionTime(), producerResponse.getCompletionTime());

        verify(authenticationService).checkRouteAccessSendMessage(request);
        verify(messageProducer).sendMediaParam(request);
    }

    @Test
    void sendMessage() {
        var messageDetails = createMessageDetails();
        var request = new MockHttpServletRequest();

        when(messageProducer.sendMessage(request)).thenReturn(messageDetails);

        ResponseEntity<?> result = producerController.sendMessage(request);

        assertNotNull(result);
        assertEquals(HttpStatus.ACCEPTED, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(messageDetails.id(), producerResponse.getRequestId());
        assertEquals(MessageStatus.ACCEPTED, producerResponse.getStatus());
        assertEquals(STATUS_URL + messageDetails.id(), producerResponse.getStatusUrl());
        assertEquals(messageDetails.completionTime(), producerResponse.getCompletionTime());

        verify(authenticationService).checkRouteAccessSendMessage(request);
        verify(messageProducer).sendMessage(request);
    }

    @Test
    void sendMediaAloneMessage() {
        var messageDetails = createMessageDetails();
        var request = new MockHttpServletRequest();
        request.addHeader(BIRUNI_UPLOAD, ALONE);

        when(messageProducer.sendMediaAlone(request)).thenReturn(messageDetails);

        ResponseEntity<?> result = producerController.sendMessage(request);

        assertNotNull(result);
        assertEquals(HttpStatus.ACCEPTED, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(messageDetails.id(), producerResponse.getRequestId());
        assertEquals(MessageStatus.ACCEPTED, producerResponse.getStatus());
        assertEquals(STATUS_URL + messageDetails.id(), producerResponse.getStatusUrl());
        assertEquals(messageDetails.completionTime(), producerResponse.getCompletionTime());

        verify(authenticationService).checkRouteAccessSendMessage(request);
        verify(messageProducer).sendMediaAlone(request);
    }

    @Test
    void sendMessageWithException() {
        var request = createMultipartRequest("invalid-value");

        assertThrows(HttpClientErrorException.class, () -> producerController.sendMessage(request));

        verify(authenticationService).checkRouteAccessSendMessage(request);
        verify(messageProducer, never()).sendMediaParam(request);
        verify(messageProducer, never()).sendMediaAlone(request);
        verify(messageProducer, never()).sendMessage(request);
    }

    @Test
    void getStatusNotFound() throws IOException {
        MessageInfo messageInfo = MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(null);

        ResponseEntity<?> result = producerController.getStatus(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
    }

    @Test
    void getStatusAccepted() throws IOException {
        MessageInfo messageInfo = MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .status(MessageStatus.ACCEPTED)
                .build();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getStatus(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);
        assertNotNull(producerResponse);
        assertEquals(messageInfo.getStatus(), producerResponse.getStatus());
    }

    @Test
    void getStatusInProgress() throws IOException {
        MessageInfo messageInfo = MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .status(MessageStatus.IN_PROGRESS)
                .build();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getStatus(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);
        assertNotNull(producerResponse);
        assertEquals(messageInfo.getStatus(), producerResponse.getStatus());
    }

    @Test
    void getStatusFailed() throws IOException {
        var messageInfo = createFailedMessageInfo();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getStatus(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(messageInfo.getErrorMessage(), producerResponse.getErrorMessage());
        assertEquals(messageInfo.getStatus(), producerResponse.getStatus());
    }

    @Test
    void getStatusCompletedContentTypeJson() throws IOException {
        var infoResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_BODY.getBytes(StandardCharsets.UTF_8))
                .build();
        MessageInfo info = createCompletedMessageInfo(infoResponse);

        when(messageTrackingService.getGeneralMessage(info.getId())).thenReturn(info);
        when(config.getResponseThresholdSize()).thenReturn(1024);

        ResponseEntity<?> result = producerController.getStatus(info.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<ObjectNode> producerResponse = getProducerResponse(result, ObjectNode.class);

        assertNotNull(producerResponse);
        assertEquals(info.getStatus(), producerResponse.getStatus());
        assertEquals(infoResponse.getStatus(), producerResponse.getResultStatusCode());
        assertEquals(infoResponse.getContentType(), producerResponse.getResultContentType());
        assertEquals(TEST_JSON_BODY, producerResponse.getResult().toString());
    }

    @Test
    void getStatusCompletedContentTypeText() throws IOException {
        var infoResponse = Response.builder()
                .status(401)
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .body(TEST_BODY.getBytes(StandardCharsets.UTF_8))
                .build();

        MessageInfo info = createCompletedMessageInfo(infoResponse);

        when(messageTrackingService.getGeneralMessage(info.getId())).thenReturn(info);
        when(config.getResponseThresholdSize()).thenReturn(1024);

        ResponseEntity<?> result = producerController.getStatus(info.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<String> producerResponse = getProducerResponse(result, String.class);

        assertNotNull(producerResponse);
        assertEquals(info.getStatus(), producerResponse.getStatus());
        assertEquals(infoResponse.getStatus(), producerResponse.getResultStatusCode());
        assertEquals(infoResponse.getContentType(), producerResponse.getResultContentType());
        assertEquals(TEST_BODY, producerResponse.getResult());
    }

    @Test
    void getStatusCompleted() throws IOException {
        var messageDetails = createMessageDetails();

        var infoResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .body(TEST_BODY.getBytes(StandardCharsets.UTF_8))
                .build();

        MessageInfo info = createCompletedMessageInfo(infoResponse);

        when(messageTrackingService.getGeneralMessage(info.getId())).thenReturn(info);
        when(config.getResponseThresholdSize()).thenReturn(1024);

        ResponseEntity<?> result = producerController.getStatus(info.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(info.getStatus(), producerResponse.getStatus());
        assertEquals(infoResponse.getStatus(), producerResponse.getResultStatusCode());
        assertEquals(infoResponse.getContentType(), producerResponse.getResultContentType());
        assertNull(producerResponse.getResult());
        assertEquals(RESULT_URL + messageDetails.id(), producerResponse.getResultUrl());
    }

    @Test
    void getStatusWithCompletedResultUrl() throws IOException {
        MessageDetails messageDetails = new MessageDetails(TEST_MESSAGE_ID, 1000L);

        var infoResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_BODY.getBytes(StandardCharsets.UTF_8))
                .build();

        MessageInfo info = createCompletedMessageInfo(infoResponse);

        when(messageTrackingService.getGeneralMessage(info.getId())).thenReturn(info);
        when(config.getResponseThresholdSize()).thenReturn(0);

        ResponseEntity<?> result = producerController.getStatus(info.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        ProducerResponse<?> producerResponse = getProducerResponse(result);

        assertNotNull(producerResponse);
        assertEquals(info.getStatus(), producerResponse.getStatus());
        assertEquals(infoResponse.getStatus(), producerResponse.getResultStatusCode());
        assertNull(producerResponse.getResult());
        assertEquals(RESULT_URL + messageDetails.id(), producerResponse.getResultUrl());
    }

    @Test
    void getResultNotFound() {
        MessageInfo messageInfo = MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .build();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(null);

        ResponseEntity<?> result = producerController.getResult(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
    }

    @Test
    void getResultCompleted() {
        var infoResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_BODY.getBytes(StandardCharsets.UTF_8))
                .build();

        MessageInfo messageInfo = createCompletedMessageInfo(infoResponse);

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getResult(messageInfo.getId());

        assertNotNull(result);
        assertEquals(infoResponse.getStatus(), result.getStatusCode().value());
        assertEquals(MediaType.valueOf(infoResponse.getContentType()), result.getHeaders().getContentType());
        assertEquals(infoResponse.getBody(), result.getBody());
    }

    @Test
    void getResultFailed() {
        MessageInfo messageInfo = createFailedMessageInfo();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getResult(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, result.getStatusCode());
        assertEquals(messageInfo.getErrorMessage(), result.getBody());
    }

    private MessageInfo createFailedMessageInfo() {
        return MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .status(MessageStatus.FAILED)
                .errorMessage("test-error-message")
                .build();
    }

    @Test
    void getResultAccepted() {
        MessageInfo messageInfo = MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .status(MessageStatus.ACCEPTED)
                .build();

        when(messageTrackingService.getGeneralMessage(messageInfo.getId())).thenReturn(messageInfo);

        ResponseEntity<?> result = producerController.getResult(messageInfo.getId());

        assertNotNull(result);
        assertEquals(HttpStatus.ACCEPTED, result.getStatusCode());
        assertEquals("Request is still processing", result.getBody());
    }

    private MessageDetails createMessageDetails() {
        return new MessageDetails(TEST_MESSAGE_ID, 1000L);
    }

    private MessageInfo createCompletedMessageInfo(Response Response) {
        return MessageInfo.builder()
                .id(TEST_MESSAGE_ID)
                .status(MessageStatus.COMPLETED)
                .response(Response)
                .build();
    }

    private MockMultipartHttpServletRequest createMultipartRequest(String biruniUpload) {
        MockMultipartHttpServletRequest request = new MockMultipartHttpServletRequest();
        request.addHeader(BIRUNI_UPLOAD, biruniUpload);
        return request;
    }


    private <T> ProducerResponse<T> getProducerResponse(ResponseEntity<?> result, Class<T> valueType) {
        return (ProducerResponse<T>) result.getBody();
    }

    private ProducerResponse<?> getProducerResponse(ResponseEntity<?> result) {
        return (ProducerResponse<?>) result.getBody();
    }
}