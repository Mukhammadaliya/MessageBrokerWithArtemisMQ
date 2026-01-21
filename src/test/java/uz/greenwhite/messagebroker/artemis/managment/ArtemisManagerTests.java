package uz.greenwhite.messagebroker.artemis.managment;

import org.mockito.Mock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.apache.activemq.artemis.api.core.SimpleString;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.apache.activemq.artemis.api.core.client.ClientSession;
import uz.greenwhite.messagebroker.TestConfig;

import java.util.HashMap;
import javax.management.ObjectName;
import javax.management.remote.JMXConnector;
import javax.management.MBeanServerConnection;
import javax.management.remote.JMXConnectorFactory;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;

@SpringBootTest
@Import(TestConfig.class)
@ActiveProfiles("test")
public class ArtemisManagerTests {
    @Mock
    private Addresses addresses;
    @Mock
    private ArtemisConnectionManager artemisConnectionManager;
    @Mock
    private MBeanServerConnection connection;
    @Mock
    private ClientSession.AddressQuery addressQuery;
    @Mock
    private JMXConnector jmxConnector;

    @Value("${artemis.broker-name}")
    private String brokerName;
    @Value("${artemis.jmx-url}")
    private String jmxUrl;
    @Value("${artemis.manager.username}")
    private String username;
    @Value("${artemis.manager.password}")
    private String password;

    private ClientSession session;
    private ArtemisManager artemisManager;
    private ObjectName brokerObjectName;

    @BeforeEach
    void setUp() throws Exception {
        brokerObjectName = new ObjectName(String.format("org.apache.activemq.artemis:broker=\"%s\"", brokerName));

        try (var mocked = mockStatic(JMXConnectorFactory.class)) {
            mocked.when(() -> JMXConnectorFactory.connect(any(), any())).
                    thenReturn(jmxConnector);

            this.session = getSession();

            when(artemisConnectionManager.getSession()).thenReturn(session);
            when(jmxConnector.getMBeanServerConnection()).thenReturn(connection);
            when(addressQuery.isExists()).thenReturn(false);

            AddressConfig addressConfig = mock(AddressConfig.class);
            QueueConfig queueConfig = mock(QueueConfig.class);

            when(addresses.getAddressConfig(any())).thenReturn(addressConfig);
            when(addressConfig.getQueueConfig(any())).thenReturn(queueConfig);

            artemisManager = new ArtemisManager(
                    brokerName,
                    jmxUrl,
                    username,
                    password,
                    addresses,
                    artemisConnectionManager);

            this.session = getSession();

            ReflectionTestUtils.setField(artemisManager, "session", session);
            ReflectionTestUtils.setField(artemisManager, "brokerObject", brokerObjectName);
        }
    }

    private ClientSession getSession() throws Exception {
        ClientSession session = mock(ClientSession.class);
        when(session.addressQuery(any())).thenReturn(addressQuery);
        when(session.queueQuery(any())).thenReturn(mock(ClientSession.QueueQuery.class));
        return session;
    }

    @Test
    void createOrUpdateAddress() throws Exception {
        when(addressQuery.isExists()).thenReturn(false);
        AddressConfig config = createAddressConfig();

        ReflectionTestUtils.invokeMethod(artemisManager, "createOrUpdateAddress", config);

        verify(session).createAddress(
                SimpleString.of(config.getAddressName()),
                config.getRoutingTypesEnum(),
                true
        );
    }

    @Test
    void createOrUpdateAddressExistingAddress() throws Exception {
        when(addressQuery.isExists()).thenReturn(true);
        AddressConfig config = createAddressConfig();

        ReflectionTestUtils.invokeMethod(artemisManager, "createOrUpdateAddress", config);

        verify(session, never()).createAddress(
                SimpleString.of(config.getAddressName()),
                config.getRoutingTypesEnum(),
                true
        );
    }

    @Test
    void updateAddress() throws Exception {
        AddressConfig addressConfig = createAddressConfig();

        ReflectionTestUtils.invokeMethod(artemisManager, "updateAddress", addressConfig);

        verify(connection).invoke(
                eq(brokerObjectName),
                eq("updateAddress"),
                eq(new Object[]{addressConfig.getAddressName(), addressConfig.getRoutingTypes().toUpperCase()}),
                eq(new String[]{String.class.getName(), String.class.getName()})
        );
    }

    @Test
    void updateAddressWithException() throws Exception {
        AddressConfig addressConfig = createAddressConfig();

        when(connection.invoke(any(), any(), any(), any())).thenThrow(new RuntimeException("Update failed"));

        ReflectionTestUtils.invokeMethod(artemisManager, "updateAddress", addressConfig);

        verify(connection).invoke(
                eq(brokerObjectName),
                eq("updateAddress"),
                eq(new Object[]{addressConfig.getAddressName(), addressConfig.getRoutingTypes().toUpperCase()}),
                eq(new String[]{String.class.getName(), String.class.getName()})
        );
    }

    @Test
    void addressSettings() throws Exception {
        AddressConfig addressConfig = createAddressConfig();

        ReflectionTestUtils.invokeMethod(artemisManager, "addAddressSettings", addressConfig);

        verify(connection).invoke(
                eq(brokerObjectName),
                eq("addAddressSettings"),
                eq(new Object[]{addressConfig.getAddressName(), addressConfig.getAddressSettings()}),
                eq(new String[]{String.class.getName(), String.class.getName()})
        );
    }

    @Test
    void createOrUpdateQueue() throws Exception {
        ClientSession.QueueQuery queueQuery = mock(ClientSession.QueueQuery.class);
        when(session.queueQuery(any())).thenReturn(queueQuery);
        when(queueQuery.isExists()).thenReturn(false);

        ReflectionTestUtils.invokeMethod(artemisManager, "createOrUpdateQueue", mock(AddressConfig.class), mock(QueueConfig.class));

        verify(session).createQueue(any());
    }

    @Test
    void createOrUpdateQueueExistingQueue() throws Exception {
        ClientSession.QueueQuery queueQuery = mock(ClientSession.QueueQuery.class);
        when(session.queueQuery(any())).thenReturn(queueQuery);
        when(queueQuery.isExists()).thenReturn(true);

        ReflectionTestUtils.invokeMethod(artemisManager, "createOrUpdateQueue", mock(AddressConfig.class), mock(QueueConfig.class));

        verify(connection).invoke(
                eq(brokerObjectName),
                eq("updateQueue"),
                any(),
                eq(new String[]{String.class.getName()})
        );
    }

    private AddressConfig createAddressConfig() {
        AddressConfig config = new AddressConfig();
        config.setAddressName("test.address");
        config.setRoutingTypes("ANYCAST");
        config.setMaxDeliveryAttempts(3);
        config.setRedeliveryDelay(1000);
        config.setRedeliveryDelayMultiplier(1.5F);
        config.setMaxSizeBytes(1024L);
        config.setPageSizeBytes(512L);
        config.setDeadLetterAddress("DLQ");
        config.setExpiryAddress("ExpiryQueue");
        config.setQueues(new HashMap<>());
        return config;
    }
}
