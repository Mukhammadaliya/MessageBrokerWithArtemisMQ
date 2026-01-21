package uz.greenwhite.messagebroker.model.api.v1.syncrequest;

import lombok.Getter;
import uz.greenwhite.messagebroker.model.api.v1.request.Request;

import java.util.List;
import java.util.ArrayList;

@Getter
public class SyncRequest {
    private final List<Request> requests = new ArrayList<>();

    public void add(Request request) {
        requests.add(request);
    }
}
