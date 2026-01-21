package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.client.RocksDBClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.model.api.v1.syncrequest.SyncRequest;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponse;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponseSave;
import uz.greenwhite.messagebroker.artemis.producer.v1.request.RequestProducer;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;

import java.util.Arrays;
import java.io.IOException;
import java.util.ArrayList;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class RequestServiceTests {
    @Mock
    private BiruniClient biruniClient;
    @Mock
    private RocksDBClient rocksDBClient;
    @Mock
    private RequestProducer requestProducer;
    @Mock
    private TaskExecutor taskExecutor;

    private RequestService requestService;

    private static final String TEST_ID = "100:123";
    private static final String TEST_COMPANY_ID = "100";
    private static final String TEST_REQUEST_ID = "123";
    private static final String TEST_JSON_CONTENT = "{\"key\":\"value\"}";

    @BeforeEach
    void setUp() {
        requestService = new RequestService(biruniClient, new ObjectMapper(), taskExecutor, rocksDBClient, requestProducer);
    }

    @Test
    void pullRequestsEmptyList() {
        when(biruniClient.pullRequests()).thenReturn(new ArrayList<>());

        requestService.pullRequests();

        verify(biruniClient, times(1)).pullRequests();
        verifyNoInteractions(rocksDBClient);
        verifyNoInteractions(requestProducer);
    }

    @Test
    void pullRequestsSuccessful() {
        Request request1 = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);
        Request request2 = createTestRequest("102", "321");

        when(biruniClient.pullRequests())
                .thenReturn(Arrays.asList(request1, request2))
                .thenReturn(new ArrayList<>());

        requestService.pullRequests();

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor, times(2)).executeTask(captor.capture());

        captor.getAllValues().forEach(Runnable::run);

        verify(biruniClient, times(2)).pullRequests();
        verify(rocksDBClient, times(2)).takeRequestMessageInfo(anyString());
        verify(rocksDBClient, times(2)).putRequestMessageInfo(anyString(), any(MessageInfo.class));
        verify(requestProducer, times(2)).sendRequest(anyString(), any(Request.class));
    }

    @Test
    void pullRequestsWithException() {
        when(biruniClient.pullRequests()).thenThrow(new RuntimeException("Test exception"));

        requestService.pullRequests();

        verify(biruniClient, times(1)).pullRequests();
        verifyNoInteractions(requestProducer);
    }

    @Test
    void acceptRequestNewRequest() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(null);

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());
        captor.getValue().run();

        verify(rocksDBClient).takeRequestMessageInfo(TEST_ID);
        verify(rocksDBClient).putRequestMessageInfo(eq(TEST_ID), any(MessageInfo.class));
        verify(requestProducer).sendRequest(TEST_ID, request);
    }

    @Test
    void acceptRequestInProgress() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        MessageInfo completedInfo = MessageInfo.builder()
                .id(TEST_ID)
                .status(MessageStatus.IN_PROGRESS)
                .build();

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(completedInfo);

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());

        captor.getValue().run();

        verify(rocksDBClient).takeRequestMessageInfo(TEST_ID);
        verify(rocksDBClient, never()).putRequestMessageInfo(eq(TEST_ID), any(MessageInfo.class));
        verify(requestProducer).sendRequest(TEST_ID, request);
    }

    @Test
    void acceptRequestAlreadyCompleted() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        MessageInfo completedInfo = MessageInfo.builder()
                .id(TEST_ID)
                .status(MessageStatus.COMPLETED)
                .build();

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(completedInfo);

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        verify(rocksDBClient).takeRequestMessageInfo(TEST_ID);
        verify(rocksDBClient, never()).putRequestMessageInfo(anyString(), any(MessageInfo.class));
        verify(requestProducer, never()).sendRequest(anyString(), any(Request.class));
    }

    @Test
    void acceptRequestWithRocksDBException() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID))
                .thenThrow(new RuntimeException("RocksDB error"));

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        verify(rocksDBClient).takeRequestMessageInfo(TEST_ID);
        verify(rocksDBClient, never()).putRequestMessageInfo(anyString(), any(MessageInfo.class));
        verify(requestProducer, never()).sendRequest(anyString(), any(Request.class));
    }

    @Test
    void acceptRequestWithRequestProducerException() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(null);
        doThrow(new RuntimeException("Producer error"))
                .when(requestProducer).sendRequest(anyString(), any(Request.class));

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());

        assertThrows(RuntimeException.class, () -> captor.getValue().run());

        verify(rocksDBClient).takeRequestMessageInfo(TEST_ID);
        verify(rocksDBClient).putRequestMessageInfo(eq(TEST_ID), any(MessageInfo.class));
        verify(requestProducer).sendRequest(TEST_ID, request);
    }

    @Test
    void acceptRequestValidatesTimestamp() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(null);

        ArgumentCaptor<MessageInfo> messageInfoCaptor = ArgumentCaptor.forClass(MessageInfo.class);

        long beforeTest = System.currentTimeMillis();
        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);
        long afterTest = System.currentTimeMillis();

        verify(rocksDBClient).putRequestMessageInfo(eq(TEST_ID), messageInfoCaptor.capture());

        MessageInfo capturedInfo = messageInfoCaptor.getValue();
        assertNotNull(capturedInfo);
        assertEquals(TEST_ID, capturedInfo.getId());
        assertEquals(MessageStatus.ACCEPTED, capturedInfo.getStatus());
        assertTrue(capturedInfo.getTimestamp() >= beforeTest);
        assertTrue(capturedInfo.getTimestamp() <= afterTest);
        assertTrue(capturedInfo.getUpdatedAt() >= beforeTest);
        assertTrue(capturedInfo.getUpdatedAt() <= afterTest);
    }

    @Test
    void acceptSyncRequest() {
        when(rocksDBClient.takeRequestMessageInfo(TEST_ID)).thenReturn(null);
        MessageInfo messageInfo = MessageInfo.builder()
                .id("100:122")
                .status(MessageStatus.ACCEPTED)
                .build();
        when(rocksDBClient.takeRequestMessageInfo(messageInfo.getId())).thenReturn(messageInfo);

        Request request = new Request();
        request.setCompanyId("100");
        request.setRequestId("123");
        request.setSyncId("122");

        ReflectionTestUtils.invokeMethod(requestService, "acceptRequest", request);

        SyncRequest syncRequest = new SyncRequest();
        syncRequest.add(request);

        verify(rocksDBClient).putSyncRequest(eq(messageInfo.getId()), argThat(s -> s.getRequests().contains(request)));
    }

    @Test
    void isSyncRequestActive() {
        boolean result = ReflectionTestUtils.invokeMethod(requestService, "isSyncRequestActive", "100", "");

        assertFalse(result);
    }

    @Test
    void isRequestActiveWhenNoSync() {
        boolean result = ReflectionTestUtils.invokeMethod(requestService, "isSyncRequestActive", "100", "122");

        assertFalse(result);
    }

    @Test
    void isSyncRequestActiveWithFinishedStatus() {
        MessageInfo messageInfo = MessageInfo.builder()
                .id("100:122")
                .status(MessageStatus.COMPLETED)
                .build();
        when(rocksDBClient.takeRequestMessageInfo(messageInfo.getId())).thenReturn(messageInfo);

        boolean result = ReflectionTestUtils.invokeMethod(requestService, "isSyncRequestActive", "100", "122");

        assertFalse(result);
    }

    @Test
    void isFinishedWithCompletedRequestMessageInfo() {
        MessageInfo messageInfo = MessageInfo.builder()
                .status(MessageStatus.COMPLETED)
                .build();

        boolean result = ReflectionTestUtils.invokeMethod(requestService, "isFinished", messageInfo);

        assertTrue(result);
    }

    @Test
    void isFinishedWithFailedRequestMessageInfo() {
        MessageInfo messageInfo = MessageInfo.builder()
                .status(MessageStatus.FAILED)
                .build();

        boolean result = ReflectionTestUtils.invokeMethod(requestService, "isFinished", messageInfo);

        assertTrue(result);
    }

    @Test
    void executeSyncRequest() {
        Request request = new Request();
        request.setCompanyId("100");
        request.setCompanyId("123");

        SyncRequest syncRequest = new SyncRequest();
        syncRequest.add(request);

        when(rocksDBClient.takeSyncRequest(TEST_ID)).thenReturn(syncRequest);

        requestService.executeSyncRequest(TEST_ID);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(taskExecutor).executeTask(captor.capture());
        captor.getValue().run();

        verify(requestProducer).sendRequest(requestService.buildCompositeId(request.getCompanyId(), request.getRequestId()), request);
        verify(rocksDBClient).deleteSyncRequest(TEST_ID);
    }

    @Test
    void executeSyncRequestWithNoSyncRequests() {
        when(rocksDBClient.takeSyncRequest(TEST_ID)).thenReturn(null);

        requestService.executeSyncRequest(TEST_ID);

        verify(requestProducer, never()).sendRequest(anyString(), any(Request.class));
        verify(rocksDBClient, never()).deleteSyncRequest(TEST_ID);
    }

    @Test
    void saveResponseSuccessful() {
        Response testResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_CONTENT.getBytes())
                .build();

        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(TEST_ID)
                .response(testResponse)
                .build();

        Response expectedBiruniResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_CONTENT.getBytes())
                .build();

        when(biruniClient.saveResponse(anyList())).thenReturn(expectedBiruniResponse);

        Response result = ReflectionTestUtils.invokeMethod(requestService, "saveResponse", message);

        verify(biruniClient).saveResponse(argThat(list -> {
            RequestResponseSave<?> save = list.getFirst();
            return TEST_COMPANY_ID.equals(save.getCompanyId()) &&
                   TEST_REQUEST_ID.equals(save.getRequestId()) &&
                   save.getResponse() != null &&
                   save.getErrorMessage() == null;
        }));

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, result.getContentType());
        assertArrayEquals(TEST_JSON_CONTENT.getBytes(), result.getBody());
    }

    @Test
    void saveResponseWithNullResponse() throws IOException {
        ResponseSaveMessage message = ResponseSaveMessage.builder()
                .id(TEST_ID)
                .response(null)
                .build();

        Response expectedBiruniResponse = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_CONTENT.getBytes())
                .build();

        when(biruniClient.saveResponse(anyList())).thenReturn(expectedBiruniResponse);

        Response result = requestService.saveResponse(message);

        verify(biruniClient).saveResponse(argThat(list -> {
            RequestResponseSave<?> save = list.getFirst();
            return TEST_COMPANY_ID.equals(save.getCompanyId()) &&
                   TEST_REQUEST_ID.equals(save.getRequestId()) &&
                   save.getResponse() == null;
        }));

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, result.getContentType());
        assertArrayEquals(TEST_JSON_CONTENT.getBytes(), result.getBody());
    }

    @Test
    void buildRequestResponseWithPlainText() {
        String textContent = "Hello World";
        Response response = Response.builder()
                .status(200)
                .contentType(MediaType.TEXT_PLAIN_VALUE)
                .body(textContent.getBytes())
                .build();

        RequestResponse<Object> result = ReflectionTestUtils.invokeMethod(
                requestService,
                "buildRequestResponse",
                response
        );

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals(MediaType.TEXT_PLAIN_VALUE, result.getContentType());
        assertEquals(textContent, result.getBody());
    }

    @Test
    void buildRequestResponseWithJsonContent() {
        Response response = Response.builder()
                .status(200)
                .contentType(MediaType.APPLICATION_JSON_VALUE)
                .body(TEST_JSON_CONTENT.getBytes())
                .build();

        RequestResponse<Object> result = ReflectionTestUtils.invokeMethod(
                requestService,
                "buildRequestResponse",
                response
        );

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals(MediaType.APPLICATION_JSON_VALUE, result.getContentType());
        assertInstanceOf(JsonNode.class, result.getBody());
        assertEquals("value", ((JsonNode) result.getBody()).get("key").asText());
    }

    @Test
    void buildRequestResponseWithBinaryContent() {
        byte[] binaryContent = new byte[]{1, 2, 3, 4, 5};
        Response response = Response.builder()
                .status(200)
                .contentType("application/octet-stream")
                .body(binaryContent)
                .build();

        RequestResponse<Object> result = ReflectionTestUtils.invokeMethod(
                requestService,
                "buildRequestResponse",
                response
        );

        assertNotNull(result);
        assertEquals(200, result.getStatus());
        assertEquals("application/octet-stream", result.getContentType());
        assertArrayEquals(binaryContent, (byte[]) result.getBody());
    }

    @Test
    void buildCompositeIdTest() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        String result = requestService.buildCompositeId(request.getCompanyId(), request.getRequestId());

        assertEquals(TEST_ID, result);
    }

    private Request createTestRequest(String companyId, String requestId) {
        Request request = new Request();
        request.setCompanyId(companyId);
        request.setRequestId(requestId);
        return request;
    }

    @Test
    void buildCompositeId() {
        Request request = createTestRequest(TEST_COMPANY_ID, TEST_REQUEST_ID);

        String result = requestService.buildCompositeId(request.getCompanyId(), request.getRequestId());

        assertEquals(TEST_ID, result);
    }

    @Test
    void parseCompositeId() {
        String[] result = requestService.parseCompositeId(TEST_ID);

        assertEquals(TEST_COMPANY_ID, result[0]);
        assertEquals(TEST_REQUEST_ID, result[1]);
    }
}