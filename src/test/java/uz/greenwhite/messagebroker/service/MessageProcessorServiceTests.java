package uz.greenwhite.messagebroker.service;

import org.mockito.Mock;
import org.mockito.InjectMocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.provider.MethodSource;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.config.ApplicationConfig;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;

import java.util.List;
import java.util.stream.Stream;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
public class MessageProcessorServiceTests {
    @Mock
    private ApplicationConfig config;
    @Mock
    private ObjectMapper objectMapper;
    @Mock
    private TaskExecutor taskExecutor;
    @Mock
    private MessageTrackingService messageTrackingService;

    @InjectMocks
    private TestMessageProcessor messageProcessor;
    private final static List<Integer> RETRYABLE_STATUSES = List.of(409, 429, 500);
    private final String TEST_MESSAGE_ID = "test-message-id";
    private static final int TEST_MAX_ATTEMPTS = 3;

    @BeforeEach
    void setUp() {
        messageProcessor = new TestMessageProcessor(config, objectMapper, taskExecutor, messageTrackingService);
    }

    @ParameterizedTest
    @MethodSource("checkForRetryTestData")
    void checkForRetry(Integer status, Integer attemptCount) {
        Response testResponse = Response.builder()
                .status(status)
                .build();

        assertDoesNotThrow(() -> messageProcessor.checkForRetry(
                TEST_MESSAGE_ID,
                attemptCount,
                TEST_MAX_ATTEMPTS,
                testResponse));
    }

    private static Stream<Arguments> checkForRetryTestData() {
        return Stream.of(
                Arguments.of(200, TEST_MAX_ATTEMPTS),
                Arguments.of(200, TEST_MAX_ATTEMPTS + 1),
                Arguments.of(RETRYABLE_STATUSES.getFirst(), TEST_MAX_ATTEMPTS),
                Arguments.of(RETRYABLE_STATUSES.getFirst(), TEST_MAX_ATTEMPTS + 1)
        );
    }

    @Test
    void checkForRetryOkStatusWithAvailableAttempt() {
        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        Response testResponse = Response.builder()
                .status(HttpStatus.OK.value())
                .build();

        assertDoesNotThrow(() -> messageProcessor.checkForRetry(
                TEST_MESSAGE_ID,
                TEST_MAX_ATTEMPTS - 1,
                TEST_MAX_ATTEMPTS,
                testResponse));

        verify(config).getRequestRetryableStatuses();
    }


    @Test
    void checkForRetryWithException() {
        when(config.getRequestRetryableStatuses()).thenReturn(RETRYABLE_STATUSES);

        Response testResponse = Response.builder()
                .status(RETRYABLE_STATUSES.getFirst())
                .body("Test".getBytes())
                .build();

        assertThrows(RuntimeException.class, () -> messageProcessor.checkForRetry(
                TEST_MESSAGE_ID,
                TEST_MAX_ATTEMPTS - 1,
                TEST_MAX_ATTEMPTS,
                testResponse));

        verify(config).getRequestRetryableStatuses();
    }


    private static class TestMessageProcessor extends MessageProcessorService {
        public TestMessageProcessor(ApplicationConfig config, ObjectMapper objectMapper, TaskExecutor taskExecutor, MessageTrackingService messageTrackingService) {
            super(config, objectMapper, taskExecutor, messageTrackingService);
        }

        @Deprecated
        @Override
        protected MessageInfo handleProcessingException(String messageId, int attemptCount, int maxAttempts, Exception e) throws Exception {
            throw new RuntimeException("Don't use");
        }
    }
}