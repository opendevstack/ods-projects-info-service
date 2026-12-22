package org.opendevstack.projects_info_service.configuration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "projects-info-service.cluster-mapping")
public class OdsClusterMappingConfiguration {
    private Map<String, String> odsToMarketplace = new HashMap<>();
}
