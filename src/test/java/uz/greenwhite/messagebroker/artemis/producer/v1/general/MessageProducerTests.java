package uz.greenwhite.messagebroker.artemis.producer.v1.general;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpHeaders;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartHttpServletRequest;
import uz.greenwhite.messagebroker.TestConfig;
import uz.greenwhite.messagebroker.s3.MinIOClient;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageDetails;
import uz.greenwhite.messagebroker.service.MessageTrackingService;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.FileData;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.SimpleMessage;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.MediaUploadMessage;

import java.util.*;
import java.io.IOException;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(TestConfig.class)
@ActiveProfiles("test")
public class MessageProducerTests {
    @Autowired
    private MessageProducer producer;
    @Autowired
    private ApplicationConfig applicationConfig;
    @MockitoBean
    private ArtemisClient artemisClient;
    @MockitoBean
    private MessageTrackingService messageTrackingService;
    @MockitoBean
    private MinIOClient minIOClient;

    private static Map<String, String> testHeaders;
    private static final String TEST_CALLBACK_URL = "https://test-callback.com";
    private static final String TEST_MESSAGE_ID = "test-message-id";
    private static final Long TEST_COMPLETION_TIME = 1000L;
    private static final String TEST_REQUEST_URI = "/test/endpoint";
    private static final String TEST_REQUEST_METHOD = "POST";
    private static final String TEST_REQUEST_BODY = "test-request-body";
    private static final String FILES_PARAM = """
            {
              "files" : [ {
                "folder_id" : "1",
                "name" : "test.png",
                "file_sha" : "\\u00000"
              } ]
            }
            """;

    @BeforeEach
    void setUp() {
        testHeaders = new HashMap<>();
        applicationConfig.getAllowedHeaders().forEach(header -> testHeaders.put(header, "test-value" + header));

        when(messageTrackingService.createRequest(any())).thenReturn(TEST_MESSAGE_ID);
    }

    @Test
    void sendMessage() {
        MockHttpServletRequest request = createRequest("text/plain");

        when(artemisClient.sendSimpleMessage(any())).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMessage(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);

        verify(artemisClient).sendSimpleMessage(
                argThat(message -> message.getId().equals(TEST_MESSAGE_ID)
                        && message.getRequestMethod().equals(TEST_REQUEST_METHOD)
                        && message.getRequestURI().equals(TEST_REQUEST_URI)
                        && message.getParameters().equals(request.getParameterMap())
                        && message.getHeaders().equals(testHeaders)
                        && Arrays.equals(message.getBody(), TEST_REQUEST_BODY.getBytes())
                        && message.getFile() == null));
    }

    @Test
    void sendMessageWithIOException() throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getInputStream()).thenThrow(new IOException("Test IO Exception"));

        assertThrows(RuntimeException.class, () -> producer.sendMessage(request));

        verify(artemisClient, never()).sendSimpleMessage(any());
    }

    @Test
    void sendMediaParamWithS3() {
        MockMultipartHttpServletRequest request = createMultipartRequest();

        when(minIOClient.isInitialized()).thenReturn(true);
        when(artemisClient.sendMediaUploadMessage(any(MediaUploadMessage.class))).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaParam(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);

        verify(artemisClient).sendMediaUploadMessage(argThat(
                message -> message.getId().equals(TEST_MESSAGE_ID)
                        && message.getRequestURI().equals(TEST_REQUEST_URI)
                        && message.getParameters().equals(request.getParameterMap())
                        && message.getHeaders().containsKey("files")
                        && message.getFormData() == null
                        && message.getFiles().getFirst().getSha() != null
                        && message.getParams().equals(FILES_PARAM)));
    }

    @Test
    void sendMediaParamWithoutS3() {
        MockMultipartHttpServletRequest request = createMultipartRequest();

        when(minIOClient.isInitialized()).thenReturn(false);
        when(artemisClient.sendMediaUploadMessage(any(MediaUploadMessage.class))).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaParam(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);

        verify(artemisClient).sendMediaUploadMessage(argThat(
                message -> message.getId().equals(TEST_MESSAGE_ID)
                        && message.getRequestURI().equals(TEST_REQUEST_URI)
                        && message.getParameters().equals(request.getParameterMap())
                        && message.getHeaders().equals(testHeaders)
                        && message.getFormData() != null
                        && message.getFiles() == null
                        && message.getParams() == null));
    }

    @Test
    void sendMediaAloneAsMultipartHttpWithS3() {
        MockMultipartHttpServletRequest request = createMultipartRequest();

        when(minIOClient.isInitialized()).thenReturn(true);
        when(artemisClient.sendSimpleMessage(any(SimpleMessage.class))).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaAlone(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);
        verify(artemisClient).sendSimpleMessage(argThat(message -> message.getId().equals(TEST_MESSAGE_ID)
                && message.getRequestMethod().equals(TEST_REQUEST_METHOD)
                && message.getRequestURI().equals(TEST_REQUEST_URI)
                && message.getParameters().equals(request.getParameterMap())
                && message.getHeaders().containsKey("files")
                && !Arrays.equals(message.getBody(), TEST_REQUEST_BODY.getBytes())
                && message.getFile().getSha() != null));
    }

    @Test
    void sendMediaAloneAsMultipartHttpWithoutS3() {
        MockMultipartHttpServletRequest request = createMultipartRequest();

        when(minIOClient.isInitialized()).thenReturn(false);
        when(artemisClient.sendMediaUploadMessage(any(MediaUploadMessage.class))).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaAlone(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);
        verify(artemisClient).sendMediaUploadMessage(argThat(
                message -> message.getId().equals(TEST_MESSAGE_ID)
                        && message.getRequestURI().equals(TEST_REQUEST_URI)
                        && message.getParameters().equals(request.getParameterMap())
                        && message.getHeaders().equals(testHeaders)
                        && message.getFormData() != null
                        && message.getFiles() == null
                        && message.getParams() == null));
    }

    @Test
    void sendMediaAloneWithS3() {
        MockHttpServletRequest request = createRequest("application/octet-stream");

        when(minIOClient.isInitialized()).thenReturn(true);
        when(artemisClient.sendSimpleMessage(any())).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaAlone(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);
        verify(artemisClient).sendSimpleMessage(argThat(message -> message.getId().equals(TEST_MESSAGE_ID)
                && message.getRequestMethod().equals(TEST_REQUEST_METHOD)
                && message.getRequestURI().equals(TEST_REQUEST_URI)
                && message.getParameters().equals(request.getParameterMap())
                && message.getHeaders().containsKey("files")
                && !Arrays.equals(message.getBody(), TEST_REQUEST_BODY.getBytes())
                && message.getFile().getSha() != null));
    }

    @Test
    void sendMediaAloneWithoutS3() {
        MockHttpServletRequest request = createRequest("application/octet-stream");

        when(minIOClient.isInitialized()).thenReturn(false);
        when(artemisClient.sendSimpleMessage(any())).thenReturn(TEST_COMPLETION_TIME);

        MessageDetails result = producer.sendMediaAlone(request);

        assertNotNull(result);
        assertEquals(TEST_MESSAGE_ID, result.id());
        assertEquals(TEST_COMPLETION_TIME, result.completionTime());
        verify(messageTrackingService).createRequest(TEST_CALLBACK_URL);
        verify(artemisClient).sendSimpleMessage(argThat(message -> message.getId().equals(TEST_MESSAGE_ID)
                && message.getRequestMethod().equals(TEST_REQUEST_METHOD)
                && message.getRequestURI().equals(TEST_REQUEST_URI)
                && message.getParameters().equals(request.getParameterMap())
                && message.getHeaders().equals(testHeaders)
                && Arrays.equals(message.getBody(), TEST_REQUEST_BODY.getBytes())
                && message.getFile() == null));
    }

    @Test
    void sendMediaAloneWithException() throws IOException {
        HttpServletRequest request = mock(HttpServletRequest.class);

        when(request.getInputStream()).thenThrow(new IOException("Test IO exception"));

        assertThrows(RuntimeException.class, () -> producer.sendMediaAlone(request));

        verify(request).getInputStream();
        verify(artemisClient, never()).sendSimpleMessage(any());
    }

    @Test
    void updateHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("content-type", "application/octet-stream");
        headers.put("biruniupload", "alone");
        headers.put("test-header", "test");

        List<Map<String, String>> files = new ArrayList<>();

        ReflectionTestUtils.invokeMethod(producer, "updateHeaders", headers, files);

        assertTrue(headers.containsKey("files"));
        assertEquals("application/json", headers.get("content-type"));
        assertFalse(headers.containsKey("biruniupload"));
        assertTrue(headers.containsKey("test-header"));
    }

    @Test
    void updateHeadersWithException() {
        Map<String, String> headers = new HashMap<>();

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(producer, "updateHeaders", headers, mock(List.class)));
    }

    @Test
    void getFormData() {
        String fileName = "file";
        String originalFileName = "test.txt";
        String contentType = "text/plain";

        MockMultipartHttpServletRequest request = new MockMultipartHttpServletRequest();

        MockMultipartFile file = new MockMultipartFile(fileName, originalFileName, contentType, TEST_REQUEST_BODY.getBytes());
        request.addFile(file);

        Map<String, FileData> result = ReflectionTestUtils.invokeMethod(producer, "getFormData", request);

        assertNotNull(result);
        assertTrue(result.containsKey(fileName));

        FileData resultFileData = result.get(fileName);
        assertEquals(originalFileName, resultFileData.getFileName());
        assertEquals(contentType, resultFileData.getContentType());
        assertArrayEquals(TEST_REQUEST_BODY.getBytes(), resultFileData.getFileContent());
    }

    @Test
    void getFormDataWithException() throws IOException {
        MockMultipartHttpServletRequest request = new MockMultipartHttpServletRequest();

        MultipartFile file = mock(MultipartFile.class);
        when(file.getBytes()).thenThrow(new IOException("Test IO exception"));
        request.addFile(file);

        assertThrows(RuntimeException.class, () -> ReflectionTestUtils.invokeMethod(producer, "getFormData", request));
    }

    private MockHttpServletRequest createRequest(String contentType) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(TEST_REQUEST_METHOD);
        request.setRequestURI(TEST_REQUEST_URI);
        request.addHeader("x-callback-url", TEST_CALLBACK_URL);
        request.setContent(TEST_REQUEST_BODY.getBytes());
        request.addParameter("param", "test-param");

        testHeaders.put(HttpHeaders.CONTENT_TYPE.toLowerCase(), contentType);
        testHeaders.forEach(request::addHeader);

        return request;
    }

    private MockMultipartHttpServletRequest createMultipartRequest() {
        MockMultipartHttpServletRequest request = new MockMultipartHttpServletRequest();
        request.setMethod(TEST_REQUEST_METHOD);
        request.setRequestURI(TEST_REQUEST_URI);
        request.addHeader("x-callback-url", TEST_CALLBACK_URL);
        request.addParameter("param", FILES_PARAM);

        testHeaders.put(HttpHeaders.CONTENT_TYPE.toLowerCase(), "multipart/form-data");
        testHeaders.forEach(request::addHeader);

        MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", "test content".getBytes());
        request.addFile(file);

        return request;
    }
}