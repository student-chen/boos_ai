package com.bossai.payment.dto;

import lombok.Data;

@Data
public class RefundOperateRequest {
    private String remark;
    private String thirdRefundNo;
    private Long operatorId;
}
