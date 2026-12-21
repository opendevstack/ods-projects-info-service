package org.opendevstack.projects_info_service.server.service;

import com.microsoft.aad.msal4j.ClientCredentialFactory;
import com.microsoft.aad.msal4j.ClientCredentialParameters;
import com.microsoft.aad.msal4j.ConfidentialClientApplication;
import com.microsoft.aad.msal4j.IAuthenticationResult;
import com.microsoft.aad.msal4j.IClientSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.ApiClient;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.api.ProjectsApi;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponse;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponseMetadata;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.ProjectsResponse;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OdsApiServiceTest {

    @Mock
    private ApiClient apiClient;

    @Mock
    private ProjectsApi projectsApi;

    private OdsApiService odsApiService;

    @BeforeEach
    void setUp() {
        var configuration = new OdsApiServiceConfiguration();
        var serviceConfiguration = new OdsApiServiceConfiguration.Service();
        serviceConfiguration.setBaseRestUrl("https://ods-api.example/v1");
        configuration.setService(serviceConfiguration);

        var params = new OdsApiServiceConfiguration.Params();
        params.setClientId("client-id");
        params.setClientSecret("client-secret");
        params.setScope("api://ods-api/.default");
        configuration.setParams(params);

        when(apiClient.setBasePath("https://ods-api.example/v1")).thenReturn(apiClient);
        odsApiService = new OdsApiService(apiClient, projectsApi, configuration, "tenant-id");
    }

    @Test
    void givenMultipleProjectPages_whenFetchProjects_thenReturnProjectsAndSetAuthorization() throws Exception {
        // given
        var firstProject = new ProjectsResponse().projectKey("project-a").location("eu");
        var secondProject = new ProjectsResponse().projectKey("project-b").location("us");
        when(projectsApi.getProjects(0, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(firstProject))
                .metadata(new GetProjectsResponseMetadata().last(false)));
        when(projectsApi.getProjects(1, 1000)).thenReturn(new GetProjectsResponse()
                .projects(List.of(secondProject))
                .metadata(new GetProjectsResponseMetadata().last(true)));

        var credential = mock(IClientSecret.class);
        var builder = mock(ConfidentialClientApplication.Builder.class);
        var application = mock(ConfidentialClientApplication.class);
        var authenticationResult = mock(IAuthenticationResult.class);

        try (MockedStatic<ClientCredentialFactory> credentialFactory = mockStatic(ClientCredentialFactory.class);
             MockedStatic<ConfidentialClientApplication> applicationFactory =
                     mockStatic(ConfidentialClientApplication.class)) {
            credentialFactory.when(() -> ClientCredentialFactory.createFromSecret("client-secret"))
                    .thenReturn(credential);
            applicationFactory.when(() -> ConfidentialClientApplication.builder("client-id", credential))
                    .thenReturn(builder);
            when(builder.authority(anyString())).thenReturn(builder);
            when(builder.build()).thenReturn(application);
            when(application.acquireToken(any(ClientCredentialParameters.class)))
                    .thenReturn(CompletableFuture.completedFuture(authenticationResult));
            when(authenticationResult.accessToken()).thenReturn("access-token");

            // when
            var result = odsApiService.fetchProjects();

            // then
            assertThat(result).containsExactly(
                    new ProjectClusterInformation("PROJECT-A", "eu"),
                    new ProjectClusterInformation("PROJECT-B", "us")
            );
            verify(projectsApi).getProjects(0, 1000);
            verify(projectsApi).getProjects(1, 1000);
            verify(apiClient).addDefaultHeader("Authorization", "Bearer access-token");
        }
    }
}
