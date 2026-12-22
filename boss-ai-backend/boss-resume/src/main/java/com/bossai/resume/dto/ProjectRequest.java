package com.bossai.resume.dto;

import lombok.Data;

@Data
public class ProjectRequest {
    private String projectName;
    private String roleName;
    private String startYm;
    private String endYm;
    private String description;
}
