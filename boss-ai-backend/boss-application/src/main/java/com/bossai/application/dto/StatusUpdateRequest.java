package com.bossai.application.dto;

import lombok.Data;

@Data
public class StatusUpdateRequest {
    private Integer toStatus;
    private String remark;
}
