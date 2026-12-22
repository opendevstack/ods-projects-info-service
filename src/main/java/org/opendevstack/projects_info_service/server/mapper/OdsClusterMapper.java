package org.opendevstack.projects_info_service.server.mapper;

import lombok.extern.slf4j.Slf4j;
import org.opendevstack.projects_info_service.configuration.OdsClusterMappingConfiguration;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OdsClusterMapper {

    private final OdsClusterMappingConfiguration configuration;

    public OdsClusterMapper(OdsClusterMappingConfiguration configuration) {
        this.configuration = configuration;
    }

    public String toMarketplaceCluster(String odsCluster) {
        var marketplaceCluster = configuration.getOdsToMarketplace().getOrDefault(odsCluster, odsCluster);
        log.debug("Mapping ODS cluster '{}' to Marketplace cluster '{}'", odsCluster, marketplaceCluster);
        return marketplaceCluster;
    }
}
