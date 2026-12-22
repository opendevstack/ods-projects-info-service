package org.opendevstack.projects_info_service.configuration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "projects-info-service.ods-api-service")
public class OdsApiServiceConfiguration {
    private Service service = new Service();
    private Params params = new Params();

    @Getter
    @Setter
    public static class Service {
        private ServiceVersion v0;
        private ServiceVersion v1;
    }

    @Getter
    @Setter
    public static class ServiceVersion {
        private String baseRestUrl;
    }

    @Getter
    @Setter
    public static class Params {
        private String clientId;
        private String clientSecret;
        private String scope;
    }
}
