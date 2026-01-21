package uz.greenwhite.messagebroker.artemis.managment;

import org.apache.activemq.artemis.api.core.RoutingType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import uz.greenwhite.messagebroker.artemis.enums.Address;
import uz.greenwhite.messagebroker.artemis.enums.Queue;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AddressesTests {
    @Mock
    private AddressConfig DLQConfig;
    @Mock
    private AddressConfig expiryQueueConfig;
    @Mock
    private AddressConfig v1DefaultConfig;
    @Mock
    private AddressConfig v1MediaConfig;
    @Mock
    private AddressConfig v1IntegrationConfig;
    @Mock
    private AddressConfig v1RequestConfig;
    @Mock
    private AddressConfig DQLFileConfig;
    @Mock
    private AddressConfig expiryQueueFileConfig;
    @Mock
    private AddressConfig v1UploadFileConfig;

    private Addresses addresses;

    @BeforeEach
    void setUp() {
        addresses = new Addresses();
    }

    @Test
    void testValidateSuccess() {
        addresses.setDLQ(DLQConfig);
        addresses.setExpiryQueue(expiryQueueConfig);
        addresses.setV1Default(v1DefaultConfig);
        addresses.setV1Media(v1MediaConfig);
        addresses.setV1Integration(v1IntegrationConfig);
        addresses.setV1Request(v1RequestConfig);
        addresses.setDLQFile(DQLFileConfig);
        addresses.setExpiryQueueFile(expiryQueueFileConfig);
        addresses.setV1UploadFile(v1UploadFileConfig);

        assertDoesNotThrow(addresses::validate);

        verify(DLQConfig).validate();
        verify(expiryQueueConfig).validate();
        verify(v1DefaultConfig).validate();
        verify(v1MediaConfig).validate();
        verify(v1IntegrationConfig).validate();
        verify(v1RequestConfig).validate();
        verify(DQLFileConfig).validate();
        verify(expiryQueueFileConfig).validate();
        verify(v1UploadFileConfig).validate();
    }

    @Test
    void testValidateNull() {
        assertThrows(NullPointerException.class, addresses::validate);
    }

    @Test
    public void testGetAddressConfig() {
        addresses.setDLQ(DLQConfig);
        addresses.setExpiryQueue(expiryQueueConfig);
        addresses.setV1Default(v1DefaultConfig);
        addresses.setV1Media(v1MediaConfig);
        addresses.setV1Integration(v1IntegrationConfig);
        addresses.setV1Request(v1RequestConfig);

        assertEquals(DLQConfig, addresses.getAddressConfig(Address.DLQ));
        assertEquals(expiryQueueConfig, addresses.getAddressConfig(Address.EXPIRY_QUEUE));
        assertEquals(v1DefaultConfig, addresses.getAddressConfig(Address.V1_DEFAULT));
        assertEquals(v1MediaConfig, addresses.getAddressConfig(Address.V1_MEDIA));
        assertEquals(v1IntegrationConfig, addresses.getAddressConfig(Address.V1_INTEGRATION));
        assertEquals(v1RequestConfig, addresses.getAddressConfig(Address.V1_REQUEST));
    }

    @Test
    public void testGetQueueConfig() {
        QueueConfig testQueueConfig = createQueueConfig();
        QueueConfig expectedQueueConfig = createQueueConfig();
        AddressConfig addressConfig = new AddressConfig();
        addressConfig.setQueues(Map.of("dlq", testQueueConfig));
        addresses.setDLQ(addressConfig);

        QueueConfig queueConfig = addresses.getQueueConfig(Queue.DLQ);

        assertEquals(expectedQueueConfig, queueConfig);
    }

    private QueueConfig createQueueConfig() {
        QueueConfig queueConfig = new QueueConfig();
        queueConfig.setName("testCfg");
        queueConfig.setRoutingType(RoutingType.ANYCAST);

        return queueConfig;
    }
}
