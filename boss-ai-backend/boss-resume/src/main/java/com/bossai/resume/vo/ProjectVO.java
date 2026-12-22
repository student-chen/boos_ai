package com.bossai.resume.vo;

import lombok.Data;

@Data
public class ProjectVO {
    private Long id;
    private String projectName;
    private String roleName;
    private String startYm;
    private String endYm;
    private String description;
}
