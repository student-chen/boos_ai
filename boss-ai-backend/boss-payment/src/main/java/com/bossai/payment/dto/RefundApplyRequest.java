package com.bossai.payment.dto;

import lombok.Data;

@Data
public class RefundApplyRequest {
    private String orderNo;
    private Integer amount;
    private String reason;
    private Integer refundChannel;
    private Long operatorId;
}
