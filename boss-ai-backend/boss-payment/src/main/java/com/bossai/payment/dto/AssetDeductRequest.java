package com.bossai.payment.dto;

import lombok.Data;

@Data
public class AssetDeductRequest {
    private Long userId;
    private Integer userRole;
    private Integer assetType;
    private Integer amount;
    private String bizType;
    private String bizId;
    private String remark;
}
