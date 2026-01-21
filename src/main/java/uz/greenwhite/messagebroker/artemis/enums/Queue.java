package uz.greenwhite.messagebroker.artemis.enums;

import lombok.Getter;
import lombok.AllArgsConstructor;

import java.util.List;
import java.util.Arrays;

@Getter
@AllArgsConstructor
public enum Queue {
    DLQ(Address.DLQ, "dlq"),
    EXPIRY_QUEUE(Address.EXPIRY_QUEUE, "expiry-queue"),
    V1_DEFAULT(Address.V1_DEFAULT, "v1-default"),
    V1_MEDIA(Address.V1_MEDIA, "v1-media"),
    V1_INTEGRATION(Address.V1_INTEGRATION, "v1-integration"),
    REQUEST_SEND(Address.V1_REQUEST, "request-send"),
    RESPONSE_LOAD(Address.V1_REQUEST, "response-load"),
    RESPONSE_SAVE(Address.V1_REQUEST, "response-save"),
    //upload file
    DLQ_FILE(Address.DLQ_FILE, "dlq-file"),
    EXPIRY_QUEUE_FILE(Address.EXPIRY_QUEUE_FILE, "expiry-queue-file"),
    V1_UPLOAD_FILE(Address.V1_UPLOAD_FILE, "upload-file");

    private final Address address;
    private final String queueKey;

    public static List<Queue> getByAddress(final Address value) {
        return Arrays.stream(Queue.values())
                .filter(queue -> queue.address.equals(value))
                .toList();
    }
}