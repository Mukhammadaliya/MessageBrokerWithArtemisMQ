package uz.greenwhite.messagebroker.artemis.managment;

import org.springframework.stereotype.Component;
import uz.greenwhite.messagebroker.artemis.enums.Queue;

@Component
public class Destinations {
    public final String defaultQueue;
    public final String mediaQueue;
    public final String integrationQueue;
    public final String requestSendQueue;
    public final String responseLoadQueue;
    public final String responseSaveQueue;

    //upload file
    public final String uploadFileQueue;

    public Destinations(Addresses addresses) {
        this.defaultQueue = getDestination(Queue.V1_DEFAULT, addresses);
        this.mediaQueue = getDestination(Queue.V1_MEDIA, addresses);
        this.integrationQueue = getDestination(Queue.V1_INTEGRATION, addresses);
        this.requestSendQueue = getDestination(Queue.REQUEST_SEND, addresses);
        this.responseLoadQueue = getDestination(Queue.RESPONSE_LOAD, addresses);
        this.responseSaveQueue = getDestination(Queue.RESPONSE_SAVE, addresses);
        this.uploadFileQueue = getDestination(Queue.V1_UPLOAD_FILE, addresses);
    }

    private String getDestination(Queue queue, Addresses addresses) {
        AddressConfig addressConfig = addresses.getAddressConfig(queue.getAddress());

        return buildDestination(
                addressConfig.getAddressName(),
                addressConfig.getQueueConfig(queue).getName());
    }

    private String buildDestination(String addressName, String queueName) {
        return addressName + "::" + queueName;
    }
}