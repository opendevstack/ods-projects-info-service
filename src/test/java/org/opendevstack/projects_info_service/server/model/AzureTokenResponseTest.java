package org.opendevstack.projects_info_service.server.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AzureTokenResponseTest {

    @Test
    void givenAzureTokenPayloadWithAdditionalFields_whenDeserialized_thenReadAccessToken() throws Exception {
        // given
        var responseBody = """
                {
                  "token_type": "Bearer",
                  "expires_in": 3600,
                  "ext_expires_in": 3600,
                  "access_token": "response-token"
                }
                """;

        // when
        var tokenResponse = new ObjectMapper().readValue(responseBody, AzureTokenResponse.class);

        // then
        assertThat(tokenResponse.getAccessToken()).isEqualTo("response-token");
    }
}
