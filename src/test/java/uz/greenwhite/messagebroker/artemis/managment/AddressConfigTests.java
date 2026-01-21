package uz.greenwhite.messagebroker.artemis.managment;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.activemq.artemis.api.core.RoutingType;
import org.apache.activemq.artemis.utils.JsonLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import uz.greenwhite.messagebroker.artemis.enums.Queue;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class AddressConfigTests {
    private AddressConfig addressConfig;

    private static final String TEST_DLQ = "dlq";
    private static final String TEST_EXPIRY_QUEUE = "expiry-queue";
    private static final String TEST_V1_DEFAULT = "v1-default";

    @BeforeEach
    void setUp() {
        addressConfig = new AddressConfig();
    }

    @Test
    public void testGetQueueConfig() {
        var testQueues = getTestQueues();
        var expectedQueues = getTestQueues();
        addressConfig.setQueues(testQueues);

        QueueConfig queueConfigDlq = addressConfig.getQueueConfig(Queue.DLQ);
        QueueConfig queueConfigExpiryQueue = addressConfig.getQueueConfig(Queue.EXPIRY_QUEUE);
        QueueConfig queueConfigV1Default = addressConfig.getQueueConfig(Queue.V1_DEFAULT);

        assertEquals(expectedQueues.get(TEST_DLQ), queueConfigDlq);
        assertEquals(expectedQueues.get(TEST_EXPIRY_QUEUE), queueConfigExpiryQueue);
        assertEquals(expectedQueues.get(TEST_V1_DEFAULT), queueConfigV1Default);
    }

    @Test
    public void testGetQueueConfigNullProperties() {
        Map<String, QueueConfig> queues = new HashMap<>();
        queues.put(TEST_DLQ, null);
        queues.put(TEST_EXPIRY_QUEUE, new QueueConfig());
        addressConfig.setQueues(queues);

        QueueConfig result = addressConfig.getQueueConfig(Queue.DLQ);

        assertNull(result);

        result = addressConfig.getQueueConfig(Queue.EXPIRY_QUEUE);

        assertNull(result.getName());
        assertNull(result.getRoutingType());
    }

    @Test
    public void testGetQueueConfigEmptyQueue() {
        addressConfig.setQueues(Collections.emptyMap());

        QueueConfig queueConfig = addressConfig.getQueueConfig(Queue.DLQ);

        assertNull(queueConfig);
    }

    @Test
    public void testGetQueueConfigException() {
        assertThrows(NullPointerException.class, () -> addressConfig.getQueueConfig(Queue.DLQ));
    }

    @Test
    public void testGetQueueConfigs() {
        var queues = getTestQueues();
        addressConfig.setQueues(queues);

        List<QueueConfig> queueConfigList = addressConfig.getQueueConfigs();

        assertEquals(3, queueConfigList.size());
        assertTrue(queueConfigList.contains(createQueueConfig("queueCfg1", RoutingType.ANYCAST)));
        assertTrue(queueConfigList.contains(createQueueConfig("queueCfg2", RoutingType.MULTICAST)));
        assertTrue(queueConfigList.contains(createQueueConfig("queueCfg3", RoutingType.ANYCAST)));
    }

    @Test
    public void testGetQueueConfigsSize() {
        var queues = new HashMap<>(getTestQueues());
        queues.put("v1-media", null);
        queues.put("request-send", null);
        addressConfig.setQueues(queues);

        List<QueueConfig> queueConfigList = addressConfig.getQueueConfigs();

        assertEquals(3, queueConfigList.size());
    }

    @Test
    public void testValidateSuccess() {
        addressConfig.setAddressName("testAddressName");
        addressConfig.setQueues(getTestQueues());

        assertDoesNotThrow(addressConfig::validate);
    }

    @Test
    public void testValidateNullAddressName() {
        addressConfig.setAddressName(null);
        addressConfig.setQueues(getTestQueues());

        assertThrows(NullPointerException.class, addressConfig::validate);
    }

    @Test
    public void testValidateNullQueues() {
        addressConfig.setAddressName("testAddressName");
        addressConfig.setQueues(null);

        assertThrows(NullPointerException.class, addressConfig::validate);
    }

    @Test
    public void testGetRoutingTypeEnumSuccess() {
        addressConfig.setRoutingTypes("MULTICAST,ANYCAST");

        var set = addressConfig.getRoutingTypesEnum();

        assertNotNull(set);
        assertEquals(2, set.size());
        assertTrue(set.contains(RoutingType.MULTICAST));
        assertTrue(set.contains(RoutingType.ANYCAST));
    }

    @Test
    public void testGetRoutingTypeEnumsNull() {
        addressConfig.setRoutingTypes(null);

        var set = addressConfig.getRoutingTypesEnum();

        assertNotNull(set);
        assertTrue(set.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"TESTCAST,ERRORCAST", "", "MULTICAST,TESTCAST"})
    public void testGetRoutingTypeEnumsException(String inputRouteTypes) {
        addressConfig.setRoutingTypes(inputRouteTypes);

        assertThrows(IllegalArgumentException.class, addressConfig::getRoutingTypesEnum);
    }

    @Test
    public void testGetAddressSettingsSuccess() throws JsonProcessingException {
        Integer maxDeliveryAttempts = 10;
        Integer reDeliveryAttempts = 200;
        Long maxSizeBytes = 10000L;
        Long pageSizeBytes = 20000L;
        String deadLetterAddress = "testDeadLetterAddress";
        String expiryAddress = "testExpiryAddress";

        addressConfig.setMaxDeliveryAttempts(maxDeliveryAttempts);
        addressConfig.setRedeliveryDelay(reDeliveryAttempts);
        addressConfig.setMaxSizeBytes(maxSizeBytes);
        addressConfig.setPageSizeBytes(pageSizeBytes);
        addressConfig.setDeadLetterAddress(deadLetterAddress);
        addressConfig.setExpiryAddress(expiryAddress);

        String jsonAddressConfig = addressConfig.getAddressSettings();
        var map = new ObjectMapper().readValue(jsonAddressConfig, HashMap.class);

        assertEquals(maxDeliveryAttempts.toString(), map.get("maxDeliveryAttempts").toString());
        assertEquals(reDeliveryAttempts.toString(), map.get("redeliveryDelay").toString());
        assertEquals(maxSizeBytes.toString(), map.get("maxSizeBytes").toString());
        assertEquals(pageSizeBytes.toString(), map.get("pageSizeBytes").toString());
        assertEquals(deadLetterAddress, map.get("deadLetterAddress").toString());
        assertEquals(expiryAddress, map.get("expiryAddress").toString());
    }

    @Test
    public void testGetAddressSettingsNulls() {
        String jsonAddressConfig = addressConfig.getAddressSettings();

        assertEquals(JsonLoader.createObjectBuilder().build().toString(), jsonAddressConfig);
    }

    private Map<String, QueueConfig> getTestQueues() {
        return Map.of(
                TEST_DLQ, createQueueConfig("queueCfg1", RoutingType.ANYCAST),
                TEST_EXPIRY_QUEUE, createQueueConfig("queueCfg2", RoutingType.MULTICAST),
                TEST_V1_DEFAULT, createQueueConfig("queueCfg3", RoutingType.ANYCAST)
        );
    }

    private QueueConfig createQueueConfig(String name, RoutingType routingType) {
        QueueConfig queueConfig = new QueueConfig();
        queueConfig.setName(name);
        queueConfig.setRoutingType(routingType);

        return queueConfig;
    }
}
