package org.opendevstack.projects_info_service.server.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class AzureTokenResponse {
    @JsonProperty("access_token")
    private String accessToken;
}
