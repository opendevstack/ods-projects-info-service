package org.opendevstack.projects_info_service.server.service;

import lombok.extern.slf4j.Slf4j;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.ApiClient;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.api.ProjectsApi;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponse;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.GetProjectsResponseMetadata;
import org.opendevstack.projects_info_service.client.ods_api_service.api_project.model.ProjectsResponse;
import org.opendevstack.projects_info_service.configuration.OdsApiServiceConfiguration;
import org.opendevstack.projects_info_service.server.annotations.CacheableWithFallback;
import org.opendevstack.projects_info_service.server.mapper.OdsClusterMapper;
import org.opendevstack.projects_info_service.server.model.ProjectClusterInformation;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
public class OdsApiService {

    private static final int PAGE_SIZE = 1000;

    private final ApiClient apiClient;
    private final ProjectsApi projectsApi;
    private final OdsApiServiceConfiguration configuration;
    private final OdsClusterMapper odsClusterMapper;
    private final OdsApiTokenService odsApiTokenService;

    public OdsApiService(
            ApiClient apiClient,
            ProjectsApi projectsApi,
            OdsApiServiceConfiguration configuration,
            OdsClusterMapper odsClusterMapper,
            OdsApiTokenService odsApiTokenService
    ) {
        this.apiClient = apiClient.setBasePath(configuration.getService().getBaseRestUrl());
        this.projectsApi = projectsApi;
        this.configuration = configuration;
        this.odsClusterMapper = odsClusterMapper;
        this.odsApiTokenService = odsApiTokenService;
    }

    @CacheableWithFallback(
            primary = "odsApiServiceProjects",
            fallback = "odsApiServiceProjects-fallback",
            defaultValue = "T(java.util.Collections).emptyList()"
    )
    public List<ProjectClusterInformation> fetchProjects() {
        apiClient.addDefaultHeader("Authorization", "Bearer " + odsApiTokenService.getAccessToken());

        var result = new ArrayList<ProjectClusterInformation>();
        var odsClusters = new LinkedHashSet<String>();
        var page = 0;

        while (true) {
            var response = getProjectsPage(page);
            validateResponse(response);

            log.trace("Processing ODS API response page {}: {}", page, response);

            var projects = response.getProjects();
            addProjects(projects, result, odsClusters);

            var metadata = response.getMetadata();
            if (!hasNextPage(metadata, projects, page)) {
                log.debug("Clusters loaded from ODS: {}", odsClusters);
                return result;
            }
            validatePageHasProjects(projects);

            page++;
        }
    }

    private void validateResponse(GetProjectsResponse response) {
        if (response == null) {
            throw new IllegalStateException("ODS API returned an empty response while fetching projects");
        }
        if (StringUtils.hasText(response.getError())) {
            throw new IllegalStateException("ODS API returned an error while fetching projects");
        }
    }

    private void addProjects(
            List<ProjectsResponse> projects,
            List<ProjectClusterInformation> result,
            LinkedHashSet<String> odsClusters
    ) {
        if (projects == null) {
            return;
        }

        for (var project : projects) {
            log.debug("Processing project: {}", project);

            if (project != null && StringUtils.hasText(project.getProjectKey())) {
                var projectInformation = toProjectClusterInformation(project);
                odsClusters.add(projectInformation.getCluster());
                result.add(projectInformation);
            }
        }
    }

    private void validatePageHasProjects(List<ProjectsResponse> projects) {
        if (projects == null || projects.isEmpty()) {
            throw new IllegalStateException("ODS API returned an empty page before the final project page");
        }
    }

    private GetProjectsResponse getProjectsPage(int page) {
        try {
            return projectsApi.getProjects(page, PAGE_SIZE);
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode().value() == HttpStatus.FORBIDDEN.value()) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unauthorized", exception);
            }
            throw exception;
        }
    }

    private ProjectClusterInformation toProjectClusterInformation(ProjectsResponse project) {
        // Mind that ODS API can return a "null" location, so don't get mad if you see it.
        if (!StringUtils.hasText(project.getLocation())) {
            throw new IllegalStateException("ODS API project is missing its location");
        }

        if (!StringUtils.hasText(project.getProjectKey())) {
            throw new IllegalStateException("ODS API project is missing its project key");
        }

        return ProjectClusterInformation.builder()
                .project(project.getProjectKey().toUpperCase(Locale.ROOT))
                .cluster(odsClusterMapper.toMarketplaceCluster(project.getLocation()))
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
