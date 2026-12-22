package org.opendevstack.projects_info_service.server.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.opendevstack.projects_info_service.configuration.AzureTokenConfiguration;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.server.model.AzureTokenResponse;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OdsApiTokenServiceTest {

    private static final String TOKEN_URL = "https://login.microsoftonline.com/tenant/oauth2/v2.0/token";

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private OdsApiServiceConfiguration odsApiServiceConfiguration;

    @Mock
    private OdsApiServiceConfiguration.Params params;

    @Mock
    private AzureTokenConfiguration azureTokenConfiguration;

    private OdsApiTokenService odsApiTokenService;

    @BeforeEach
    void setUp() {
        when(odsApiServiceConfiguration.getParams()).thenReturn(params);
        when(params.getClientId()).thenReturn("client-id");
        when(params.getClientSecret()).thenReturn("client-secret");
        when(params.getScope()).thenReturn("api://ods-api/.default");
        when(azureTokenConfiguration.getUrl()).thenReturn(TOKEN_URL);

        odsApiTokenService = new OdsApiTokenService(
                restTemplate,
                odsApiServiceConfiguration,
                azureTokenConfiguration
        );
    }

    @Test
    void givenValidTokenResponse_whenGetAccessToken_thenPostClientCredentialsFormAndReturnToken() {
        // given
        var tokenResponse = new AzureTokenResponse();
        tokenResponse.setAccessToken("access-token");
        when(restTemplate.postForEntity(
                eq(TOKEN_URL),
                any(HttpEntity.class),
                eq(AzureTokenResponse.class)
        )).thenReturn(new ResponseEntity<>(tokenResponse, HttpStatus.OK));

        // when
        var accessToken = odsApiTokenService.getAccessToken();

        // then
        assertThat(accessToken).isEqualTo("access-token");

        var requestCaptor = ArgumentCaptor.forClass(Object.class);
        verify(restTemplate).postForEntity(eq(TOKEN_URL), requestCaptor.capture(), eq(AzureTokenResponse.class));
        assertThat(requestCaptor.getValue()).isInstanceOf(HttpEntity.class);

        var request = (HttpEntity<?>) requestCaptor.getValue();
        assertThat(request.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_FORM_URLENCODED);
        assertThat(request.getBody()).isInstanceOf(MultiValueMap.class);

        var form = (MultiValueMap<?, ?>) request.getBody();
        assertThat((Object) form.get("grant_type")).isEqualTo(List.of("client_credentials"));
        assertThat((Object) form.get("client_id")).isEqualTo(List.of("client-id"));
        assertThat((Object) form.get("client_secret")).isEqualTo(List.of("client-secret"));
        assertThat((Object) form.get("scope")).isEqualTo(List.of("api://ods-api/.default"));
    }

    @Test
    void givenTokenResponseWithoutAccessToken_whenGetAccessToken_thenThrow() {
        // given
        when(restTemplate.postForEntity(
                eq(TOKEN_URL),
                any(HttpEntity.class),
                eq(AzureTokenResponse.class)
        )).thenReturn(new ResponseEntity<>(new AzureTokenResponse(), HttpStatus.OK));

        // when / then
        assertThatThrownBy(() -> odsApiTokenService.getAccessToken())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Azure token endpoint did not return an access token");
    }

    @Test
    void givenNonSuccessfulTokenResponse_whenGetAccessToken_thenThrow() {
        // given
        var tokenResponse = new AzureTokenResponse();
        tokenResponse.setAccessToken("access-token");
        when(restTemplate.postForEntity(
                eq(TOKEN_URL),
                any(HttpEntity.class),
                eq(AzureTokenResponse.class)
        )).thenReturn(new ResponseEntity<>(tokenResponse, HttpStatus.BAD_REQUEST));

        // when / then
        assertThatThrownBy(() -> odsApiTokenService.getAccessToken())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Azure token endpoint did not return an access token");
    }

    @Test
    void givenNullTokenResponseBody_whenGetAccessToken_thenThrow() {
        // given
        when(restTemplate.postForEntity(
                eq(TOKEN_URL),
                any(HttpEntity.class),
                eq(AzureTokenResponse.class)
        )).thenReturn(new ResponseEntity<>(null, HttpStatus.OK));

        // when / then
        assertThatThrownBy(() -> odsApiTokenService.getAccessToken())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Azure token endpoint did not return an access token");
    }

}
