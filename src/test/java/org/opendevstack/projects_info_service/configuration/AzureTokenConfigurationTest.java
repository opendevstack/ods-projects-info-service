package org.opendevstack.projects_info_service.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AzureTokenConfigurationTest {

    @Test
    void givenAzureTokenUrl_whenBound_thenExposeUrl() {
        // given
        var properties = Map.of("azure.token.url", "https://login.microsoftonline.com/tenant/token");
        var binder = new Binder(new MapConfigurationPropertySource(properties));

        // when
        var configuration = binder.bind("azure.token", Bindable.of(AzureTokenConfiguration.class)).get();

        // then
        assertThat(configuration.getUrl()).isEqualTo("https://login.microsoftonline.com/tenant/token");
    }
}
