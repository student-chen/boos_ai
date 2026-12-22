package com.bossai.payment.dto;

import lombok.Data;

@Data
public class AssetGrantRequest {
    private Long userId;
    private Integer userRole;
    private Integer assetType;
    private Integer changeAmount;
    private String bizType;
    private String bizId;
    private String remark;
}
