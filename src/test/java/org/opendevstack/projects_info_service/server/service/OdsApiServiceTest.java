package org.opendevstack.projects_info_service.server.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.ApiClient;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.api.ProjectsApi;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponse;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponseMetadata;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.ProjectsResponse;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.configuration.OdsClusterMappingConfiguration;
import org.opendevstack.projects_info_service.server.mapper.OdsClusterMapper;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OdsApiServiceTest {

    @Mock
    private ApiClient apiClient;

    @Mock
    private ProjectsApi projectsApi;

    @Mock
    private OdsApiTokenService odsApiTokenService;

    private OdsClusterMapper odsClusterMapper;

    private OdsApiService odsApiService;

    @BeforeEach
    void setUp() {
        var configuration = new OdsApiServiceConfiguration();
        var serviceConfiguration = new OdsApiServiceConfiguration.Service();
        var serviceV1Configuration = new OdsApiServiceConfiguration.ServiceVersion();
        serviceV1Configuration.setBaseRestUrl("https://ods-api.example/v1");
        serviceConfiguration.setV1(serviceV1Configuration);
        configuration.setService(serviceConfiguration);

        var clusterMappingConfiguration = new OdsClusterMappingConfiguration();
        clusterMappingConfiguration.setOdsToMarketplace(Map.of("nah", "us"));
        odsClusterMapper = spy(new OdsClusterMapper(clusterMappingConfiguration));

        when(apiClient.setBasePath("https://ods-api.example/v1")).thenReturn(apiClient);
        odsApiService = new OdsApiService(
                apiClient,
                projectsApi,
                configuration,
                odsClusterMapper,
                odsApiTokenService
        );
    }

    @Test
    void givenMultipleProjectPages_whenFetchProjects_thenReturnProjectsAndSetAuthorization() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        var firstProject = new ProjectsResponse().projectKey("project-a").location("eu");
        var secondProject = new ProjectsResponse().projectKey("project-b").location("nah");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(firstProject))
                .metadata(new GetProjectsResponseMetadata().last(false)));
        when(projectsApi.getProjects(1, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(secondProject))
                .metadata(new GetProjectsResponseMetadata().last(true)));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).containsExactly(
                new ProjectClusterInformation("PROJECT-A", "eu"),
                new ProjectClusterInformation("PROJECT-B", "us")
        );
        verify(odsClusterMapper, times(2)).toMarketplaceCluster("eu");
        verify(odsClusterMapper, times(2)).toMarketplaceCluster("nah");
        var authorizationHeader = ArgumentCaptor.forClass(String.class);
        verify(projectsApi).getProjects(0, 1000);
        verify(projectsApi).getProjects(1, 1000);
        verify(apiClient).addDefaultHeader(eq("Authorization"), authorizationHeader.capture());
        assertThat(authorizationHeader.getValue()).startsWith("Bearer ");
    }

    @Test
    void givenForbiddenResponseFromOds_whenFetchProjects_thenThrowUnauthorizedResponseStatus() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenThrow(new HttpClientErrorException(HttpStatus.FORBIDDEN));

        // when
        var exception = assertThrows(ResponseStatusException.class, () -> odsApiService.fetchProjects());

        // then
        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
