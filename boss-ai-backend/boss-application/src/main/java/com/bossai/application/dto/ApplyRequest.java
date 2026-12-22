package com.bossai.application.dto;

import lombok.Data;

@Data
public class ApplyRequest {
    private Long jobId;
    private Long resumeId;
    private String greeting;
}
