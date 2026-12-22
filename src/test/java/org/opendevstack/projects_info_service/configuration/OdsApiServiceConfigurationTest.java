package org.opendevstack.projects_info_service.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OdsApiServiceConfigurationTest {

    @Test
    void givenOdsClusterMappingProperties_whenBound_thenExposeMappings() {
        // given
        var properties = Map.of("projects-info-service.cluster-mapping.ods-to-marketplace.NAH", "US");
        var binder = new Binder(new MapConfigurationPropertySource(properties));

        // when
        var configuration = binder.bind(
                "projects-info-service.cluster-mapping",
                Bindable.of(OdsClusterMappingConfiguration.class)
        ).get();

        // then
        assertThat(configuration.getOdsToMarketplace()).containsEntry("NAH", "US");
    }

    @Test
    void givenOdsApiServiceProperties_whenBound_thenExposeServiceAndParams() {
        // given
        var properties = Map.of(
                "projects-info-service.ods-api-service.service.v0.base-rest-url", "https://ods-api.example/v0",
                "projects-info-service.ods-api-service.service.v1.base-rest-url", "https://ods-api.example/v1",
                "projects-info-service.ods-api-service.params.client_id", "client-id",
                "projects-info-service.ods-api-service.params.client_secret", "client-secret",
                "projects-info-service.ods-api-service.params.scope", "api-scope"
        );
        var binder = new Binder(new MapConfigurationPropertySource(properties));

        // when
        var configuration = binder.bind(
                "projects-info-service.ods-api-service",
                Bindable.of(OdsApiServiceConfiguration.class)
        ).get();

        // then
        assertThat(configuration.getService().getV0().getBaseRestUrl()).isEqualTo("https://ods-api.example/v0");
        assertThat(configuration.getService().getV1().getBaseRestUrl()).isEqualTo("https://ods-api.example/v1");
        assertThat(configuration.getParams().getClientId()).isEqualTo("client-id");
        assertThat(configuration.getParams().getClientSecret()).isEqualTo("client-secret");
        assertThat(configuration.getParams().getScope()).isEqualTo("api-scope");
    }
}
