package com.bossai.application.dto;

import lombok.Data;

@Data
public class EnsureRequest {
    private Long jobId;
    private Long userId;
    private Long recruiterId;
    private Long companyId;
    private Integer source;
    private Integer round;
}
