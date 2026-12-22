package org.opendevstack.projects_info_service.server.service;

import org.opendevstack.projects_info_service.configuration.ProjectFilterConfiguration;
import org.opendevstack.projects_info_service.server.dto.ProjectInfo;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class EdpProjectsServiceTest {

    EdpProjectsService edpProjectsService;

    @BeforeEach
    void setUp() {
        // Initialize EdpProjectsService with a mock or test configuration
        ProjectFilterConfiguration projectFilterConfiguration = new ProjectFilterConfiguration();
        projectFilterConfiguration.setProjectRolesGroupPrefix("MY-PROJECT-PREFIX");
        projectFilterConfiguration.setProjectRolesGroupSuffixes(List.of("TEAM", "MANAGER", "ADMIN"));

        edpProjectsService = new EdpProjectsService(projectFilterConfiguration);
    }

    @Test
    void givenASetOfAzureGroups_andOpenshiftProjects_whenFilterProjects_thenReturnFilteredSet() {
        // given
        Set<String> azureGroups = Set.of(
                "MY-PROJECT-PREFIX-EDPC-TEAM",
                "MY-PROJECT-PREFIX-DEVSTACK-MANAGER",
                "MY-PROJECT-PREFIX-OTHERPROJECT-OTHERGROUP",
                "UNRELATED-GROUP"
        );
        List<ProjectClusterInformation> projectClusterInformations = List.of(
                new ProjectClusterInformation("edpc","eu_dev"),
                new ProjectClusterInformation("devstack","us_test"));

        // when
        Set<ProjectInfo> filteredProjects = edpProjectsService.filterProjects(azureGroups, projectClusterInformations);

        // then
        assertThat(filteredProjects).hasSize(2);
        assertThat(filteredProjects)
                .extracting(ProjectInfo::getProjectKey)
                .containsExactlyInAnyOrder("edpc", "devstack");
    }

    @Test
    void givenSuffixesWithAndWithoutLeadingHyphen_whenFilterProjects_thenTrimAndRemoveSuffixes() {
        // given
        ProjectFilterConfiguration projectFilterConfiguration = new ProjectFilterConfiguration();
        projectFilterConfiguration.setProjectRolesGroupPrefix("MY-PROJECT-PREFIX");
        projectFilterConfiguration.setProjectRolesGroupSuffixes(List.of("TEAM", "-ADMIN"));

        var service = new EdpProjectsService(projectFilterConfiguration);
        Set<String> azureGroups = Set.of(
                "MY-PROJECT-PREFIX-EDPC-TEAM",
                "MY-PROJECT-PREFIX-DEVSTACK-ADMIN",
                "MY-PROJECT-PREFIX-OTHERPROJECT-OTHERGROUP",
                "UNRELATED-GROUP"
        );
        List<ProjectClusterInformation> projectClusterInformations = List.of(
                new ProjectClusterInformation("edpc", "eu_dev"),
                new ProjectClusterInformation("devstack", "us_test"),
                new ProjectClusterInformation("ignored", "us_test")
        );

        // when
        Set<ProjectInfo> filteredProjects = service.filterProjects(azureGroups, projectClusterInformations);

        // then
        assertThat(filteredProjects)
                .extracting(ProjectInfo::getProjectKey)
                .containsExactlyInAnyOrder("edpc", "devstack");
    }
}
