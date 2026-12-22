package com.bossai.application.dto;

import lombok.Data;

@Data
public class InternalStatusRequest {
    private Integer toStatus;
    private String remark;
    private Long operatorId;
}
