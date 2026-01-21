package uz.greenwhite.messagebroker.artemis.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class QueueTests {
    @Test
    void testEnumValues() {
        Queue[] queues = Queue.values();
        assertEquals(11, queues.length);

        assertQueueProperties(Queue.DLQ, Address.DLQ, "dlq");
        assertQueueProperties(Queue.EXPIRY_QUEUE, Address.EXPIRY_QUEUE, "expiry-queue");
        assertQueueProperties(Queue.V1_DEFAULT, Address.V1_DEFAULT, "v1-default");
        assertQueueProperties(Queue.V1_MEDIA, Address.V1_MEDIA, "v1-media");
        assertQueueProperties(Queue.V1_INTEGRATION, Address.V1_INTEGRATION, "v1-integration");
        assertQueueProperties(Queue.REQUEST_SEND, Address.V1_REQUEST, "request-send");
        assertQueueProperties(Queue.RESPONSE_LOAD, Address.V1_REQUEST, "response-load");
        assertQueueProperties(Queue.RESPONSE_SAVE, Address.V1_REQUEST, "response-save");
        assertQueueProperties(Queue.DLQ_FILE, Address.DLQ_FILE, "dlq-file");
        assertQueueProperties(Queue.EXPIRY_QUEUE_FILE, Address.EXPIRY_QUEUE_FILE, "expiry-queue-file");
        assertQueueProperties(Queue.V1_UPLOAD_FILE, Address.V1_UPLOAD_FILE, "upload-file");

    }

    private void assertQueueProperties(Queue queue, Address expectedAddress, String expectedQueueKey) {
        assertEquals(expectedAddress, queue.getAddress());
        assertEquals(expectedQueueKey, queue.getQueueKey());
    }

    @ParameterizedTest
    @MethodSource("testInput")
    void testGetByAddress(Address inputAddress, List<Queue> inputQueueList) {
        List<Queue> listQueue = Queue.getByAddress(inputAddress);

        assertEquals(inputQueueList.size(), listQueue.size());
        assertEquals(inputQueueList, listQueue);
    }

    private static Stream<Arguments> testInput() {
        return Stream.of(
                Arguments.of(Address.DLQ, List.of(Queue.DLQ)),
                Arguments.of(Address.EXPIRY_QUEUE, List.of(Queue.EXPIRY_QUEUE)),
                Arguments.of(Address.V1_DEFAULT, List.of(Queue.V1_DEFAULT)),
                Arguments.of(Address.V1_MEDIA, List.of(Queue.V1_MEDIA)),
                Arguments.of(Address.V1_INTEGRATION, List.of(Queue.V1_INTEGRATION)),
                Arguments.of(Address.V1_REQUEST, List.of(Queue.REQUEST_SEND, Queue.RESPONSE_LOAD, Queue.RESPONSE_SAVE))
        );
    }

    @Test
    void testGetByAddressEmptyList() {
        List<Queue> listQueue = Queue.getByAddress(null);

        assertTrue(listQueue.isEmpty());
    }
}
