package org.opendevstack.projects_info_service.server.service;

import com.microsoft.aad.msal4j.ClientCredentialFactory;
import com.microsoft.aad.msal4j.ClientCredentialParameters;
import com.microsoft.aad.msal4j.ConfidentialClientApplication;
import com.microsoft.aad.msal4j.IAuthenticationResult;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.ApiClient;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.api.ProjectsApi;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponseMetadata;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.ProjectsResponse;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.server.annotations.CacheableWithFallback;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.MalformedURLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutionException;

@Service
public class OdsApiService {

    private static final int PAGE_SIZE = 1000;

    private final ApiClient apiClient;
    private final ProjectsApi projectsApi;
    private final OdsApiServiceConfiguration configuration;
    private final String tenantId;

    public OdsApiService(
            ApiClient apiClient,
            ProjectsApi projectsApi,
            OdsApiServiceConfiguration configuration,
            @Value("${spring.cloud.azure.active-directory.profile.tenant-id}") String tenantId
    ) {
        this.apiClient = apiClient.setBasePath(configuration.getService().getBaseRestUrl());
        this.projectsApi = projectsApi;
        this.configuration = configuration;
        this.tenantId = tenantId;
    }

    @CacheableWithFallback(
            primary = "odsApiServiceProjects",
            fallback = "odsApiServiceProjects-fallback",
            defaultValue = "T(java.util.Collections).emptyList()"
    )
    public List<ProjectClusterInformation> fetchProjects() {
        apiClient.addDefaultHeader("Authorization", "Bearer " + acquireAccessToken());

        var result = new ArrayList<ProjectClusterInformation>();
        var page = 0;

        while (true) {
            var response = projectsApi.getProjects(page, PAGE_SIZE);
            if (response == null) {
                throw new IllegalStateException("ODS API returned an empty response while fetching projects");
            }
            if (StringUtils.hasText(response.getError())) {
                throw new IllegalStateException("ODS API returned an error while fetching projects");
            }

            var projects = response.getProjects();
            if (projects != null) {
                projects.stream()
                        .filter(project -> project != null && StringUtils.hasText(project.getProjectKey()))
                        .map(this::toProjectClusterInformation)
                        .forEach(result::add);
            }

            var metadata = response.getMetadata();
            if (!hasNextPage(metadata, projects, page)) {
                return result;
            }
            if (projects == null || projects.isEmpty()) {
                throw new IllegalStateException("ODS API returned an empty page before the final project page");
            }

            page++;
        }
    }

    private String acquireAccessToken() {
        var params = configuration.getParams();
        var authority = "https://login.microsoftonline.com/" + tenantId;

        try {
            var application = ConfidentialClientApplication
                    .builder(params.getClientId(), ClientCredentialFactory.createFromSecret(params.getClientSecret()))
                    .authority(authority)
                    .build();
            var tokenParameters = ClientCredentialParameters.builder(Set.of(params.getScope())).build();
            IAuthenticationResult authenticationResult = application.acquireToken(tokenParameters).get();
            return authenticationResult.accessToken();
        } catch (MalformedURLException e) {
            throw new IllegalStateException("Invalid authority URL for ODS API token acquisition", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while acquiring ODS API access token", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Failed to acquire ODS API access token", e);
        }
    }

    private ProjectClusterInformation toProjectClusterInformation(ProjectsResponse project) {
        if (!StringUtils.hasText(project.getLocation())) {
            throw new IllegalStateException("ODS API project is missing its location");
        }

        return ProjectClusterInformation.builder()
                .project(project.getProjectKey().toUpperCase(Locale.ROOT))
                .cluster(project.getLocation())
                .build();
    }

    private boolean hasNextPage(
            GetProjectsResponseMetadata metadata,
            List<ProjectsResponse> projects,
            int currentPage
    ) {
        if (metadata != null) {
            if (Boolean.TRUE.equals(metadata.getLast())) {
                return false;
            }
            if (Boolean.FALSE.equals(metadata.getLast())) {
                return true;
            }
            if (metadata.getTotalPages() != null) {
                return currentPage + 1 < metadata.getTotalPages();
            }
        }

        if (projects == null || projects.size() < PAGE_SIZE) {
            return false;
        }
        if (metadata == null) {
            throw new IllegalStateException("ODS API omitted pagination metadata for a full project page");
        }
        return true;
    }
}
