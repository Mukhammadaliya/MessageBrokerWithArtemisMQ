package uz.greenwhite.messagebroker.service;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Scheduled;
import uz.greenwhite.messagebroker.client.BiruniClient;
import uz.greenwhite.messagebroker.client.RocksDBClient;
import uz.greenwhite.messagebroker.model.api.v1.Response;
import uz.greenwhite.messagebroker.components.TaskExecutor;
import uz.greenwhite.messagebroker.model.api.v1.MessageInfo;
import uz.greenwhite.messagebroker.model.api.v1.MessageStatus;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;
import uz.greenwhite.messagebroker.model.api.v1.syncrequest.SyncRequest;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponse;
import uz.greenwhite.messagebroker.model.api.v1.request.RequestResponseSave;
import uz.greenwhite.messagebroker.artemis.producer.v1.request.RequestProducer;
import uz.greenwhite.messagebroker.model.api.v1.request.broker.ResponseSaveMessage;

import java.util.List;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
@Slf4j
@RequiredArgsConstructor
public class RequestService {
    private final BiruniClient biruniClient;
    private final ObjectMapper objectMapper;
    private final TaskExecutor taskExecutor;
    private final RocksDBClient rocksDBClient;
    private final RequestProducer requestProducer;

    @Scheduled(fixedDelayString = "${bmb.request-pull-period}")
    public void pullRequests() {
        try {
            List<Request> requests;
            do {
                requests = biruniClient.pullRequests();

                requests.forEach(this::acceptRequest);
            } while (!requests.isEmpty());
        } catch (Exception e) {
            log.error("Error while pull requests: {}", e.getMessage());
        }
    }

    private void acceptRequest(Request request) {
        try {
            String id = buildCompositeId(request.getCompanyId(), request.getRequestId());
            MessageInfo info = rocksDBClient.takeRequestMessageInfo(id);

            if (info == null) {
                info = MessageInfo.builder()
                        .id(id)
                        .status(MessageStatus.ACCEPTED)
                        .timestamp(System.currentTimeMillis())
                        .updatedAt(System.currentTimeMillis())
                        .build();
                rocksDBClient.putRequestMessageInfo(id, info);
            } else if (isFinished(info)) {
                log.warn("Accept request: Request message with id {} already completed/failed", id);
                return;
            }

            if (isSyncRequestActive(request.getCompanyId(), request.getSyncId())) {
                String syncId = buildCompositeId(request.getCompanyId(), request.getSyncId());

                SyncRequest syncRequest = rocksDBClient.takeSyncRequest(syncId);
                if (syncRequest == null) {
                    syncRequest = new SyncRequest();
                }
                syncRequest.add(request);

                rocksDBClient.putSyncRequest(syncId, syncRequest);
            } else {
                taskExecutor.executeTask(() -> requestProducer.sendRequest(id, request));
            }
        } catch (Exception e) {
            log.error("Error accepting request. company_id {} request_id {}", request.getCompanyId(), request.getRequestId(), e);
        }
    }

    private boolean isFinished(MessageInfo info) {
        return info.getStatus() == MessageStatus.COMPLETED || info.getStatus() == MessageStatus.FAILED;
    }

    private boolean isSyncRequestActive(String companyId, String syncId) {
        if (syncId == null || syncId.isEmpty()) {
            return false;
        }

        String compositeSyncId = buildCompositeId(companyId, syncId);
        MessageInfo syncInfo = rocksDBClient.takeRequestMessageInfo(compositeSyncId);

        return syncInfo != null && !isFinished(syncInfo);
    }

    public void executeSyncRequest(String id) {
        SyncRequest syncRequest = rocksDBClient.takeSyncRequest(id);

        if (syncRequest == null) return;

        syncRequest.getRequests().forEach(request -> taskExecutor.executeTask(() -> {
            String childId = buildCompositeId(request.getCompanyId(), request.getRequestId());
            requestProducer.sendRequest(childId, request);
        }));

        rocksDBClient.deleteSyncRequest(id);
    }

    public Response saveResponse(ResponseSaveMessage message) throws IOException {
        String[] ids = parseCompositeId(message.getId());
        Response response = message.getResponse();

        var body = RequestResponseSave.builder()
                .companyId(ids[0])
                .requestId(ids[1])
                .response(response == null ? null : buildRequestResponse(response))
                .errorMessage(message.getErrorMessage())
                .build();

        return biruniClient.saveResponse(List.of(body));
    }

    private RequestResponse<Object> buildRequestResponse(Response response) throws IOException {
        var mediaType = MediaType.valueOf(response.getContentType());

        var responseBuilder = RequestResponse.builder()
                .contentType(response.getContentType())
                .status(response.getStatus());

        if (mediaType.isCompatibleWith(MediaType.APPLICATION_JSON)) {
            responseBuilder.body(objectMapper.readTree(response.getBody()));
        } else if (mediaType.isCompatibleWith(MediaType.TEXT_PLAIN)) {
            responseBuilder.body(new String(response.getBody(), StandardCharsets.UTF_8));
        } else {
            responseBuilder.body(response.getBody());
        }
        return responseBuilder.build();
    }

    public String buildCompositeId(String companyId, String requestId) {
        return String.format("%s:%s", companyId, requestId);
    }

    public String[] parseCompositeId(String id) {
        return id.split(":");
    }
}
