package uz.greenwhite.messagebroker.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.client.RocksDBClient;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.Response;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MessageTrackingServiceTests {
    @Mock
    private RocksDBClient dbClient;

    @InjectMocks
    private MessageTrackingService trackingService;

    private final String TEST_REQUEST_ID = "32f2755e-59b7-45fa-ac9a-dbba9f1536e8";
    private final MessageStatus TEST_STATUS = MessageStatus.ACCEPTED;
    private final String TEST_URL = "testUrl";
    private final String TEST_ERROR_MESSAGE = "Test Error Message";

    @Test
    void testCreateRequestSuccess() {
        long beforeTestTime = System.currentTimeMillis();
        String requestId = trackingService.createRequest(TEST_URL);
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).putGeneralMessageInfo(
                eq(requestId),
                argThat(arg -> arg.getCallbackUrl().equals(TEST_URL) &&
                        arg.getStatus() == MessageStatus.ACCEPTED &&
                        arg.getId().equals(requestId) &&
                        isWithinTimeRange(arg.getTimestamp(), beforeTestTime, afterTestTime))
        );
    }

    @Test
    void testCreateRequestException() {
        doThrow(new RuntimeException("Simulated Runtime Exception")).when(dbClient).putGeneralMessageInfo(anyString(), any(MessageInfo.class));

        RuntimeException exception = assertThrows(RuntimeException.class, () -> trackingService.createRequest("testUrl"));

        assertEquals("Simulated Runtime Exception", exception.getCause().getMessage());
    }

    @Test
    void testSetInProgressGeneralMessageStatus() {
        when(dbClient.getGeneralMessageInfo(TEST_REQUEST_ID)).thenReturn(getTestInfo());

        trackingService.setInProgressGeneralMessageStatus(TEST_REQUEST_ID);

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putGeneralMessageInfo(eq(TEST_REQUEST_ID), argThat(arg -> arg.getStatus() == MessageStatus.IN_PROGRESS));
    }

    @Test
    void testResetRequestMessageStatus() {
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(getTestInfo());

        trackingService.resetRequestMessageStatus(TEST_REQUEST_ID);

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putRequestMessageInfo(eq(TEST_REQUEST_ID), argThat(arg -> arg.getStatus() == MessageStatus.ACCEPTED));
    }

    @Test
    void testSetInProgressRequestMessageStatus() {
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(getTestInfo());

        trackingService.setInProgressRequestMessageStatus(TEST_REQUEST_ID);

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putRequestMessageInfo(eq(TEST_REQUEST_ID), argThat(arg -> arg.getStatus() == MessageStatus.IN_PROGRESS));
    }

    @Test
    void testResetGeneralMessageStatus() {
        when(dbClient.getGeneralMessageInfo(TEST_REQUEST_ID)).thenReturn(getTestInfo());

        trackingService.resetGeneralMessageStatus(TEST_REQUEST_ID);

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putGeneralMessageInfo(eq(TEST_REQUEST_ID), argThat(arg -> arg.getStatus() == MessageStatus.ACCEPTED));
    }

    @Test
    void testUpdateGeneralMessageStatus() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getGeneralMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        ReflectionTestUtils.invokeMethod(trackingService, "updateGeneralMessageStatus", TEST_REQUEST_ID, TEST_STATUS);
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putGeneralMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(TEST_STATUS, messageInfo.getStatus());
        assertTrue(isWithinTimeRange(messageInfo.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testUpdateRequestMessageStatus() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        ReflectionTestUtils.invokeMethod(trackingService, "updateRequestMessageStatus", TEST_REQUEST_ID, TEST_STATUS);
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putRequestMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(TEST_STATUS, messageInfo.getStatus());
        assertTrue(isWithinTimeRange(messageInfo.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testSetGeneralMessageResponse() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getGeneralMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        MessageInfo info = trackingService.setGeneralMessageResponse(TEST_REQUEST_ID, getTestResponse());
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putGeneralMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(MessageStatus.COMPLETED, info.getStatus());
        assertEquals(getTestResponse(), info.getResponse());
        assertTrue(isWithinTimeRange(info.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testSetRequestMessageResponse() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        MessageInfo info = trackingService.setRequestMessageResponse(TEST_REQUEST_ID, getTestResponse());
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putRequestMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(MessageStatus.COMPLETED, info.getStatus());
        assertEquals(getTestResponse(), info.getResponse());
        assertTrue(isWithinTimeRange(info.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testSetGeneralErrorMessage() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getGeneralMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        MessageInfo info = trackingService.setGeneralErrorMessage(TEST_REQUEST_ID, TEST_ERROR_MESSAGE);
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putGeneralMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(MessageStatus.FAILED, info.getStatus());
        assertEquals(TEST_ERROR_MESSAGE, info.getErrorMessage());
        assertTrue(isWithinTimeRange(info.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testSetRequestErrorMessage() {
        MessageInfo messageInfo = getTestInfo();
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        long beforeTestTime = System.currentTimeMillis();
        MessageInfo info = trackingService.setRequestErrorMessage(TEST_REQUEST_ID, TEST_ERROR_MESSAGE);
        long afterTestTime = System.currentTimeMillis();

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);
        verify(dbClient).putRequestMessageInfo(TEST_REQUEST_ID, messageInfo);

        assertEquals(MessageStatus.FAILED, info.getStatus());
        assertEquals(TEST_ERROR_MESSAGE, info.getErrorMessage());
        assertTrue(isWithinTimeRange(info.getUpdatedAt(), beforeTestTime, afterTestTime));
    }

    @Test
    void testGetGeneralMessageSuccess() {
        when(dbClient.getGeneralMessageInfo(anyString())).thenReturn(getTestInfo());

        MessageInfo info = trackingService.getGeneralMessage(TEST_REQUEST_ID);

        verify(dbClient).getGeneralMessageInfo(TEST_REQUEST_ID);

        assertEquals(getTestInfo(), info);
    }

    @Test
    void testGetGeneralMessageException() {
        when(dbClient.getGeneralMessageInfo(anyString())).thenThrow(RuntimeException.class);

        MessageInfo info = trackingService.getGeneralMessage(TEST_REQUEST_ID);

        assertNull(info);
    }

    @Test
    void testGetRequestMessageSuccess() {
        when(dbClient.getRequestMessageInfo(anyString())).thenReturn(getTestInfo());

        MessageInfo info = trackingService.getRequestMessage(TEST_REQUEST_ID);

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);

        assertEquals(getTestInfo(), info);
    }

    @Test
    void testGetRequestMessageException() {
        when(dbClient.getRequestMessageInfo(anyString())).thenThrow(RuntimeException.class);

        MessageInfo info = trackingService.getRequestMessage(TEST_REQUEST_ID);

        assertNull(info);
    }

    @Test
    void testIsRequestMessageCompleted() {
        MessageInfo messageInfo = getTestInfo();
        messageInfo.setStatus(MessageStatus.COMPLETED);
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        boolean isCompleted = trackingService.isRequestMessageCompleted(TEST_REQUEST_ID);

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);

        assertTrue(isCompleted);
    }

    @ParameterizedTest
    @EnumSource(value = MessageStatus.class, names = {"FAILED", "ACCEPTED", "IN_PROGRESS"})
    void testIsRequestMessageNotCompleted(MessageStatus status) {
        MessageInfo messageInfo = getTestInfo();
        messageInfo.setStatus(status);
        when(dbClient.getRequestMessageInfo(TEST_REQUEST_ID)).thenReturn(messageInfo);

        boolean isCompleted = trackingService.isRequestMessageCompleted(TEST_REQUEST_ID);

        verify(dbClient).getRequestMessageInfo(TEST_REQUEST_ID);

        assertFalse(isCompleted);
    }

    private MessageInfo getTestInfo() {
        return MessageInfo.builder()
                .id(TEST_REQUEST_ID)
                .status(TEST_STATUS)
                .callbackUrl(TEST_URL)
                .response(getTestResponse())
                .build();
    }

    private Response getTestResponse() {
        return Response.builder()
                .status(200)
                .contentType("application/json")
                .body("testBody".getBytes())
                .build();
    }

    private boolean isWithinTimeRange(long timestamp, long startTime, long endTime) {
        return startTime <= timestamp && timestamp <= endTime;
    }
}
