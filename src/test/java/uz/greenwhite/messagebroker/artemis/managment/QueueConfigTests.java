package uz.greenwhite.messagebroker.artemis.managment;

import org.apache.activemq.artemis.api.core.RoutingType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class QueueConfigTests {
    @Test
    public void testValidateSuccess() {
        QueueConfig config = new QueueConfig();
        config.setName("testName");
        config.setRoutingType(RoutingType.ANYCAST);

        assertDoesNotThrow(config::validate);
    }

    @Test
    public void testValidateNullName() {
        QueueConfig config = new QueueConfig();
        config.setName(null);
        config.setRoutingType(RoutingType.MULTICAST);

        assertThrows(NullPointerException.class, config::validate);
    }

    @Test
    public void testValidateNullRoutingType() {
        QueueConfig config = new QueueConfig();
        config.setName("testName");
        config.setRoutingType(null);

        assertThrows(NullPointerException.class, config::validate);
    }
}
