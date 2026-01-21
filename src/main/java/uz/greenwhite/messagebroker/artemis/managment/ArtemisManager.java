package uz.greenwhite.messagebroker.artemis.managment;

import lombok.extern.slf4j.Slf4j;
import org.apache.activemq.artemis.api.core.*;
import org.springframework.stereotype.Component;
import org.apache.activemq.artemis.api.core.client.*;
import org.springframework.beans.factory.annotation.Value;
import uz.greenwhite.messagebroker.artemis.enums.Queue;
import uz.greenwhite.messagebroker.artemis.enums.Address;

import java.util.Map;
import java.util.HashMap;
import javax.management.*;
import javax.management.remote.JMXConnector;
import javax.management.remote.JMXServiceURL;
import javax.management.remote.JMXConnectorFactory;

@Component
@Slf4j
public class ArtemisManager {
    private final Addresses addresses;
    private final ClientSession session;
    private final ObjectName brokerObject;
    private final MBeanServerConnection connection;

    public ArtemisManager(@Value("${artemis.broker-name}") String brokerName,
                          @Value("${artemis.jmx-url}") String jmxUrl,
                          @Value("${artemis.manager.username}") String username,
                          @Value("${artemis.manager.password}") String password,
                          Addresses addresses, ArtemisConnectionManager artemisConnectionManager) throws Exception {
        this.addresses = addresses;
        this.session = artemisConnectionManager.getSession();

        this.brokerObject = new ObjectName(String.format("org.apache.activemq.artemis:broker=\"%s\"", brokerName));
        JMXServiceURL serviceURL = new JMXServiceURL(jmxUrl);

        Map<String, Object> env = new HashMap<>();
        env.put(JMXConnector.CREDENTIALS, new String[]{username, password});

        try (JMXConnector connector = JMXConnectorFactory.connect(serviceURL, env)) {
            connection = connector.getMBeanServerConnection();
            createOrUpdateResources();
        }
    }

    private void createOrUpdateResources() throws Exception {
        for (Address addressEnum : Address.values()) {
            AddressConfig address = addresses.getAddressConfig(addressEnum);

            createOrUpdateAddress(address);
            addAddressSettings(address);

            for (Queue queue : Queue.getByAddress(addressEnum)) {
                createOrUpdateQueue(address, address.getQueueConfig(queue));
            }
        }
    }

    private void createOrUpdateAddress(AddressConfig address) throws Exception {
        SimpleString addressName = SimpleString.of(address.getAddressName());
        ClientSession.AddressQuery addressQuery = session.addressQuery(addressName);

        if (addressQuery.isExists()) {
            updateAddress(address);
        } else {
            session.createAddress(addressName, address.getRoutingTypesEnum(), true);

            log.info("Created address: {}", addressName);
        }
    }

    private void updateAddress(AddressConfig address) {
        try {
            connection.invoke(brokerObject, "updateAddress",
                    new Object[]{address.getAddressName(), address.getRoutingTypes().toUpperCase()},
                    new String[]{String.class.getName(), String.class.getName()});

            log.info("Updated address: {}", address.getAddressName());
        } catch (Exception e) {
            log.warn("Failed to update address: {} message: {}", address.getAddressName(), e.getMessage());
        }
    }

    public void addAddressSettings(AddressConfig address) throws Exception {
        connection.invoke(brokerObject, "addAddressSettings",
                new Object[]{address.getAddressName(), address.getAddressSettings()},
                new String[]{String.class.getName(), String.class.getName()});

        log.info("Successfully added address settings for: {}", address.getAddressName());
    }

    private void createOrUpdateQueue(AddressConfig address, QueueConfig queueConfig) throws Exception {
        QueueConfiguration queueConfiguration = QueueConfiguration.of(
                        SimpleString.of(queueConfig.getName()))
                .setAddress(SimpleString.of(address.getAddressName()))
                .setMaxConsumers(queueConfig.getMaxConsumers())
                .setRoutingType(queueConfig.getRoutingType())
                .setRingSize(queueConfig.getRingSize())
                .setDurable(true);

        ClientSession.QueueQuery query = session.queueQuery(SimpleString.of(queueConfig.getName()));

        if (query.isExists()) {
            connection.invoke(brokerObject, "updateQueue",
                    new Object[]{queueConfiguration.toJSON()},
                    new String[]{String.class.getName()});

            log.info("Updated queue: {} for address: {}", queueConfig.getName(), address.getAddressName());
        } else {
            session.createQueue(queueConfiguration);

            log.info("Created queue: {} for address: {}", queueConfig.getName(), address.getAddressName());
        }
    }
}