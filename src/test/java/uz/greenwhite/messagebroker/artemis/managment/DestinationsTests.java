package uz.greenwhite.messagebroker.artemis.managment;

import org.apache.activemq.artemis.api.core.RoutingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import uz.greenwhite.messagebroker.artemis.enums.Address;
import uz.greenwhite.messagebroker.artemis.enums.Queue;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DestinationsTests {
    @Mock
    private Addresses addresses;

    private final AddressConfig addressConfig = new AddressConfig();

    private Destinations destinations;
    private final String TEST_ADDRESS_NAME = "testAddressName";
    private final String TEST_QUEUE_NAME = "testV1Default";

    @BeforeEach
    void setUp() {
        addressConfig.setQueues(getTestQueues());
        addressConfig.setAddressName(TEST_ADDRESS_NAME);
        when(addresses.getAddressConfig(any(Address.class))).thenReturn(addressConfig);

        destinations = new Destinations(addresses);
    }

    @Test
    public void testGetDestination() {
        String destination = ReflectionTestUtils.invokeMethod(destinations, "getDestination", Queue.V1_DEFAULT, addresses);

        assertNotNull(destination);
        assertEquals(String.format("%s::%s", TEST_ADDRESS_NAME, TEST_QUEUE_NAME), destination);
    }

    @Test
    public void testBuildDestination() {
        String destination = ReflectionTestUtils.invokeMethod(destinations, "buildDestination", TEST_ADDRESS_NAME, TEST_QUEUE_NAME);

        assertNotNull(destination);
        assertEquals(String.format("%s::%s", TEST_ADDRESS_NAME, TEST_QUEUE_NAME), destination);
    }

    private Map<String, QueueConfig> getTestQueues() {
        return Map.of(Queue.V1_DEFAULT.getQueueKey(), createQueueConfig(TEST_QUEUE_NAME),
                Queue.V1_INTEGRATION.getQueueKey(), createQueueConfig("testV1Integration"),
                Queue.V1_MEDIA.getQueueKey(), createQueueConfig("testV1Media"),
                Queue.REQUEST_SEND.getQueueKey(), createQueueConfig("testRequestSend"),
                Queue.RESPONSE_LOAD.getQueueKey(), createQueueConfig("testResponseLoad"),
                Queue.RESPONSE_SAVE.getQueueKey(), createQueueConfig("testResponseSave"),
                Queue.DLQ_FILE.getQueueKey(),createQueueConfig("testDQLFile"),
                Queue.EXPIRY_QUEUE_FILE.getQueueKey(), createQueueConfig("testExpiryQueueFile"),
                Queue.V1_UPLOAD_FILE.getQueueKey(), createQueueConfig("testV1UploadFile"));
    }

    private QueueConfig createQueueConfig(String name) {
        QueueConfig queueConfig = new QueueConfig();
        queueConfig.setName(name);
        queueConfig.setRoutingType(RoutingType.ANYCAST);

        return queueConfig;
    }
}
