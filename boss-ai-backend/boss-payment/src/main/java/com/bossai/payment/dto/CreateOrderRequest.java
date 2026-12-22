package com.bossai.payment.dto;

import lombok.Data;

@Data
public class CreateOrderRequest {
    private Long packageId;
    private Integer quantity;
    private Integer payChannel;
}
