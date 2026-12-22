package org.opendevstack.projects_info_service.server.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.ApiClient;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.api.ProjectsApi;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponse;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponseMetadata;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.ProjectsResponse;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.configuration.OdsClusterMappingConfiguration;
import org.opendevstack.projects_info_service.server.mapper.OdsClusterMapper;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.spy;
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
        serviceConfiguration.setBaseRestUrl("https://ods-api.example/v1");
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
        verify(odsClusterMapper).toMarketplaceCluster("eu");
        verify(odsClusterMapper).toMarketplaceCluster("nah");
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

    @Test
    void givenEmptyResponseFromOds_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(null);

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API returned an empty response while fetching projects");
    }

    @Test
    void givenErrorResponseFromOds_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse().error("request failed"));

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API returned an error while fetching projects");
    }

    @Test
    void givenProjectWithoutLocation_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(new ProjectsResponse().projectKey("project-a")))
                .metadata(new GetProjectsResponseMetadata().last(true)));

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API project is missing its location");
    }

    @Test
    void givenInvalidProjects_whenFetchProjects_thenIgnoreThem() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(Arrays.asList(null, new ProjectsResponse().projectKey(" ").location("eu")))
                .metadata(new GetProjectsResponseMetadata().last(true)));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void givenTotalPagesMetadata_whenFetchProjects_thenRequestRemainingPages() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(new ProjectsResponse().projectKey("project-a").location("eu")))
                .metadata(new GetProjectsResponseMetadata().totalPages(2)));
        when(projectsApi.getProjects(1, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(new ProjectsResponse().projectKey("project-b").location("nah")))
                .metadata(new GetProjectsResponseMetadata().totalPages(2)));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).containsExactly(
                new ProjectClusterInformation("PROJECT-A", "eu"),
                new ProjectClusterInformation("PROJECT-B", "us")
        );
    }

    @Test
    void givenEmptyPageMarkedAsNonFinal_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of())
                .metadata(new GetProjectsResponseMetadata().last(false)));

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API returned an empty page before the final project page");
    }

    @Test
    void givenNullProjectListMarkedAsNonFinal_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .metadata(new GetProjectsResponseMetadata().last(false)));

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API returned an empty page before the final project page");
    }

    @Test
    void givenMissingMetadataAndPartialPage_whenFetchProjects_thenReturnProjects() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(new ProjectsResponse().projectKey("project-a").location("eu"))));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).containsExactly(new ProjectClusterInformation("PROJECT-A", "eu"));
    }

    @Test
    void givenPartialPageAndUnspecifiedLastFlag_whenFetchProjects_thenReturnProjects() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(new ProjectsResponse().projectKey("project-a").location("eu")))
                .metadata(new GetProjectsResponseMetadata()));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).containsExactly(new ProjectClusterInformation("PROJECT-A", "eu"));
    }

    @Test
    void givenMissingMetadataAndNoProjects_whenFetchProjects_thenReturnEmptyList() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse());

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void givenFullPageWithoutMetadata_whenFetchProjects_thenThrow() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        var projects = Collections.nCopies(
                1000,
                new ProjectsResponse().projectKey("project-a").location("eu")
        );
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse().projects(projects));

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ODS API omitted pagination metadata for a full project page");
    }

    @Test
    void givenFullPageAndUnspecifiedLastFlag_whenFetchProjects_thenRequestNextPage() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        var projects = Collections.nCopies(
                1000,
                new ProjectsResponse().projectKey("project-a").location("eu")
        );
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(projects)
                .metadata(new GetProjectsResponseMetadata()));
        when(projectsApi.getProjects(1, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of())
                .metadata(new GetProjectsResponseMetadata().last(true)));

        // when
        var result = odsApiService.fetchProjects();

        // then
        assertThat(result).hasSize(1000);
        verify(projectsApi).getProjects(1, 1000);
    }

    @Test
    void givenNonForbiddenClientErrorFromOds_whenFetchProjects_thenRethrowIt() {
        // given
        when(odsApiTokenService.getAccessToken()).thenReturn("access-token");
        var exception = new HttpClientErrorException(HttpStatus.BAD_REQUEST);
        when(projectsApi.getProjects(0, 1000)).thenThrow(exception);

        // when / then
        assertThatThrownBy(() -> odsApiService.fetchProjects())
                .isSameAs(exception);
    }
}
