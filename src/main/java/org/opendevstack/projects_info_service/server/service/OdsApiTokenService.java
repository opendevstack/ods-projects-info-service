package org.opendevstack.projects_info_service.server.service;

import org.opendevstack.projects_info_service.configuration.AzureTokenConfiguration;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.server.model.AzureTokenResponse;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

@Service
public class OdsApiTokenService {

    private final RestTemplate restTemplate;
    private final OdsApiServiceConfiguration odsApiServiceConfiguration;
    private final AzureTokenConfiguration azureTokenConfiguration;

    public OdsApiTokenService(
            RestTemplate restTemplate,
            OdsApiServiceConfiguration odsApiServiceConfiguration,
            AzureTokenConfiguration azureTokenConfiguration
    ) {
        this.restTemplate = restTemplate;
        this.odsApiServiceConfiguration = odsApiServiceConfiguration;
        this.azureTokenConfiguration = azureTokenConfiguration;
    }

    public String getAccessToken() {
        var params = odsApiServiceConfiguration.getParams();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", params.getClientId());
        form.add("client_secret", params.getClientSecret());
        form.add("scope", params.getScope());

        var request = new HttpEntity<>(form, headers);
        var response = restTemplate.postForEntity(
                azureTokenConfiguration.getUrl(),
                request,
                AzureTokenResponse.class
        );
        var tokenResponse = response.getBody();

        if (!response.getStatusCode().is2xxSuccessful()
                || tokenResponse == null
                || !StringUtils.hasText(tokenResponse.getAccessToken())) {
            throw new IllegalStateException("Azure token endpoint did not return an access token");
        }

        return tokenResponse.getAccessToken();
    }
}
