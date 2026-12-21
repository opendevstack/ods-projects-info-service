package org.opendevstack.projects_info_service.server.model;

public class ProjectClusterInformationMother {

    public static ProjectClusterInformation of() {
        return ProjectClusterInformation.builder()
                .project("mother-project-key")
                .cluster("eu")
                .build();
    }
}
