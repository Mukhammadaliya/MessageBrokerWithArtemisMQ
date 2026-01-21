package uz.greenwhite.messagebroker.artemis.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Getter
public enum Address {
    DLQ, EXPIRY_QUEUE, V1_DEFAULT, V1_MEDIA, V1_INTEGRATION, V1_REQUEST,
    //upload file
    DLQ_FILE, EXPIRY_QUEUE_FILE, V1_UPLOAD_FILE;
}
