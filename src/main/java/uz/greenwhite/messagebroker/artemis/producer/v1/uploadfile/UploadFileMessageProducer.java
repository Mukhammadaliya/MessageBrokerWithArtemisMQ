package uz.greenwhite.messagebroker.artemis.producer.v1.uploadfile;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.artemis.producer.v1.ArtemisClient;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.File;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.UploadFileMessage;

import java.util.Collection;

@Service
@RequiredArgsConstructor
public class UploadFileMessageProducer {

    private final ArtemisClient artemisClient;

    public void send(String id, File file) {
        UploadFileMessage message = new UploadFileMessage(id, file);

        artemisClient.sendUploadFileMessage(message);
    }

    public void send(String id, Collection<File> files) {
        for (File file : files) {
            send(id, file);
        }
    }
}
