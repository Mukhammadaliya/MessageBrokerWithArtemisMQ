package uz.greenwhite.messagebroker.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.file.FileService;
import uz.greenwhite.messagebroker.model.api.v1.general.broker.UploadFileMessage;

@Service
@RequiredArgsConstructor
public class FileMessageConsumer {
    private final FileService fileService;

    public void consume(UploadFileMessage message) {
        fileService.uploadFile(message.getFile());
    }
}
