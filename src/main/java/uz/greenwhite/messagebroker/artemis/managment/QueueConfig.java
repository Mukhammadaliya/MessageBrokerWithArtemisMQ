package uz.greenwhite.messagebroker.artemis.managment;

import lombok.Data;
import org.apache.activemq.artemis.api.core.RoutingType;

import java.util.Objects;

@Data
public class QueueConfig {
    private String name;
    private RoutingType routingType;
    private Integer maxConsumers;
    private String consumerConcurrency;
    private Long ringSize;

    public void validate() {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(routingType, "routingType must not be null");
    }
}