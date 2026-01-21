package uz.greenwhite.messagebroker.artemis.managment;

import lombok.Data;
import org.apache.activemq.artemis.utils.JsonLoader;
import org.apache.activemq.artemis.api.core.RoutingType;
import org.apache.activemq.artemis.json.JsonObjectBuilder;
import uz.greenwhite.messagebroker.artemis.enums.Queue;

import java.util.*;
import java.util.stream.Collectors;

@Data
public class AddressConfig {
    private String addressName;
    private String routingTypes;
    private Integer maxDeliveryAttempts;
    private Integer redeliveryDelay;
    private Float redeliveryDelayMultiplier;
    private Long maxSizeBytes;
    private Long pageSizeBytes;
    private String deadLetterAddress;
    private String expiryAddress;
    private Map<String, QueueConfig> queues;

    public QueueConfig getQueueConfig(Queue queue) {
        return queues.get(queue.getQueueKey());
    }

    public List<QueueConfig> getQueueConfigs() {
        return queues.values().stream().filter(Objects::nonNull).collect(Collectors.toList());
    }

    public void validate() {
        Objects.requireNonNull(addressName, "addressName must not be null");
        Objects.requireNonNull(queues, "queues must not be null");
        queues.values().forEach(QueueConfig::validate);
    }

    public EnumSet<RoutingType> getRoutingTypesEnum() {
        if (routingTypes == null) return EnumSet.noneOf(RoutingType.class);
        return Arrays.stream(routingTypes.toUpperCase().split(","))
                .map(RoutingType::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoutingType.class)));
    }

    public String getAddressSettings() {
        JsonObjectBuilder builder = JsonLoader.createObjectBuilder();

        if (getMaxDeliveryAttempts() != null) {
            builder.add("maxDeliveryAttempts", getMaxDeliveryAttempts());
        }
        if (getRedeliveryDelay() != null) {
            builder.add("redeliveryDelay", getRedeliveryDelay());
        }
        if (getMaxSizeBytes() != null) {
            builder.add("maxSizeBytes", getMaxSizeBytes());
        }
        if (getPageSizeBytes() != null) {
            builder.add("pageSizeBytes", getPageSizeBytes());
        }
        if (getDeadLetterAddress() != null) {
            builder.add("deadLetterAddress", getDeadLetterAddress());
        }
        if (getExpiryAddress() != null) {
            builder.add("expiryAddress", getExpiryAddress());
        }
        return builder.build().toString();
    }
}
