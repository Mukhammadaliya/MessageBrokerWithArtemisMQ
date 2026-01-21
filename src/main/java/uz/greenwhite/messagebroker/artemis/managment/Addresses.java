package uz.greenwhite.messagebroker.artemis.managment;

import lombok.Data;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import uz.greenwhite.messagebroker.artemis.enums.Queue;
import uz.greenwhite.messagebroker.artemis.enums.Address;

import java.util.Objects;

@Configuration
@ConfigurationProperties(prefix = "artemis.addresses")
@Data
public class Addresses {
    private AddressConfig DLQ;
    private AddressConfig expiryQueue;
    private AddressConfig v1Default;
    private AddressConfig v1Media;
    private AddressConfig v1Integration;
    private AddressConfig v1Request;
    private AddressConfig DLQFile;
    private AddressConfig expiryQueueFile;
    private AddressConfig v1UploadFile;

    @PostConstruct
    public void validate() {
        Objects.requireNonNull(DLQ, "DLQ configuration must not be null");
        DLQ.validate();

        Objects.requireNonNull(expiryQueue, "expiryQueue configuration must not be null");
        expiryQueue.validate();

        Objects.requireNonNull(v1Default, "v1Default configuration must not be null");
        v1Default.validate();

        Objects.requireNonNull(v1Media, "v1Media configuration must not be null");
        v1Media.validate();

        Objects.requireNonNull(v1Integration, "v1Integration configuration must not be null");
        v1Integration.validate();

        Objects.requireNonNull(v1Request, "v1Request configuration must not be null");
        v1Request.validate();

        Objects.requireNonNull(DLQFile, "DLQFile configuration must not be null");
        DLQFile.validate();

        Objects.requireNonNull(expiryQueueFile, "ExpiryQueueFile configuration must not be null");
        expiryQueueFile.validate();

        Objects.requireNonNull(v1UploadFile, "v1UploadFile configuration must not be null");
        v1UploadFile.validate();
    }

    public AddressConfig getAddressConfig(Address address) {
        return switch (address) {
            case DLQ -> DLQ;
            case EXPIRY_QUEUE -> expiryQueue;
            case V1_DEFAULT -> v1Default;
            case V1_MEDIA -> v1Media;
            case V1_INTEGRATION -> v1Integration;
            case V1_REQUEST -> v1Request;
            case DLQ_FILE -> DLQFile;
            case EXPIRY_QUEUE_FILE -> expiryQueueFile;
            case V1_UPLOAD_FILE -> v1UploadFile;
        };
    }

    public QueueConfig getQueueConfig(Queue queue) {
        AddressConfig addressConfig = getAddressConfig(queue.getAddress());
        return addressConfig.getQueueConfig(queue);
    }
}
