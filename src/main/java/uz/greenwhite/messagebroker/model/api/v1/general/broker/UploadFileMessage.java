package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import lombok.Data;
import lombok.AllArgsConstructor;

import java.io.Serializable;

@Data
@AllArgsConstructor
public class UploadFileMessage implements Serializable {
    private String id;
    private File file;
}
