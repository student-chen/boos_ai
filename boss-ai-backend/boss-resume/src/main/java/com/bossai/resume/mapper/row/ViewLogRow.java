package com.bossai.resume.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class ViewLogRow {
    private String viewerName;
    private String companyName;
    private String jobTitle;
    private Integer viewType;
    private OffsetDateTime createdAt;
}
