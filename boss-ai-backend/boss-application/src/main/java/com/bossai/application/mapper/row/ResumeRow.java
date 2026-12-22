package com.bossai.application.mapper.row;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class ResumeRow {
    private Long id;
    private Long userId;
    private String title;
    private Integer completeness;
    private Integer isOpen;
    private OffsetDateTime updatedAt;
}
