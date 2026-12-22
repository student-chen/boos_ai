package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_order")
public class PayOrderEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Integer userRole;
    private Long packageId;
    private String packageSnapshot;
    private Integer quantity;
    private Integer originalAmount;
    private Integer discountAmount;
    private Integer payAmount;
    private Integer payChannel;
    private Integer status;
    private String payNo;
    private OffsetDateTime paidAt;
    private OffsetDateTime expireAt;
    private String clientIp;
    private String idempotencyKey;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
