package uz.greenwhite.messagebroker.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import uz.greenwhite.messagebroker.client.RocksDBClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class MessageTrackingService {
    private final RocksDBClient dbClient;

    public String createRequest(String callbackUrl) {
        String requestId = UUID.randomUUID().toString();

        MessageInfo info = MessageInfo.builder()
                .id(requestId)
                .status(MessageStatus.ACCEPTED)
                .callbackUrl(callbackUrl)
                .timestamp(System.currentTimeMillis())
                .updatedAt(System.currentTimeMillis())
                .build();

        try {
            dbClient.putGeneralMessageInfo(requestId, info);
            return requestId;
        } catch (Exception e) {
            log.error("Error creating request", e);
            throw new RuntimeException("Error creating request", e);
        }
    }

    public void setInProgressGeneralMessageStatus(String requestId) {
        updateGeneralMessageStatus(requestId, MessageStatus.IN_PROGRESS);
    }

    public void resetGeneralMessageStatus(String requestId) {
        updateGeneralMessageStatus(requestId, MessageStatus.ACCEPTED);
    }

    public void setInProgressRequestMessageStatus(String requestId) {
        updateRequestMessageStatus(requestId, MessageStatus.IN_PROGRESS);
    }

    public void resetRequestMessageStatus(String requestId) {
        updateRequestMessageStatus(requestId, MessageStatus.ACCEPTED);
    }

    private void updateGeneralMessageStatus(String requestId, MessageStatus status) {
        MessageInfo info = dbClient.getGeneralMessageInfo(requestId);
        info.setStatus(status);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putGeneralMessageInfo(requestId, info);
    }

    private void updateRequestMessageStatus(String requestId, MessageStatus status) {
        MessageInfo info = dbClient.getRequestMessageInfo(requestId);
        info.setStatus(status);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putRequestMessageInfo(requestId, info);
    }

    public MessageInfo setGeneralMessageResponse(String requestId, Response response) {
        MessageInfo info = dbClient.getGeneralMessageInfo(requestId);

        info.setStatus(MessageStatus.COMPLETED);
        info.setResponse(response);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putGeneralMessageInfo(requestId, info);

        return info;
    }

    public MessageInfo setRequestMessageResponse(String requestId, Response response) {
        MessageInfo info = dbClient.getRequestMessageInfo(requestId);

        info.setStatus(MessageStatus.COMPLETED);
        info.setResponse(response);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putRequestMessageInfo(requestId, info);

        return info;
    }

    public MessageInfo setGeneralErrorMessage(String requestId, String errorMessage) {
        MessageInfo info = dbClient.getGeneralMessageInfo(requestId);

        info.setStatus(MessageStatus.FAILED);
        info.setErrorMessage(errorMessage);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putGeneralMessageInfo(requestId, info);

        return info;
    }

    public MessageInfo setRequestErrorMessage(String requestId, String errorMessage) {
        MessageInfo info = dbClient.getRequestMessageInfo(requestId);

        info.setStatus(MessageStatus.FAILED);
        info.setErrorMessage(errorMessage);
        info.setUpdatedAt(System.currentTimeMillis());

        dbClient.putRequestMessageInfo(requestId, info);

        return info;
    }

    public MessageInfo getGeneralMessage(String requestId) {
        try {
            return dbClient.getGeneralMessageInfo(requestId);
        } catch (Exception e) {
            log.error("Error reading request status", e);
            return null;
        }
    }

    public MessageInfo getRequestMessage(String requestId) {
        try {
            return dbClient.getRequestMessageInfo(requestId);
        } catch (Exception e) {
            log.error("Error reading request status", e);
            return null;
        }
    }

    public boolean isRequestMessageCompleted(String id) {
        return getRequestMessage(id).getStatus().equals(MessageStatus.COMPLETED);
    }
}