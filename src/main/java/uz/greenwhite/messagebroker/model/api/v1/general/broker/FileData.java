package uz.greenwhite.messagebroker.model.api.v1.general.broker;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FileData {
    private String fileName;
    private String contentType;
    private byte[] fileContent;
}
