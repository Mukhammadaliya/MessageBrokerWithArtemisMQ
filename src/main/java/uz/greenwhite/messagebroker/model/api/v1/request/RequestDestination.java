package uz.greenwhite.messagebroker.model.api.v1.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum RequestDestination {
    @JsonProperty("A")
    APPLICATION,
    @JsonProperty("B")
    BROKER
}
