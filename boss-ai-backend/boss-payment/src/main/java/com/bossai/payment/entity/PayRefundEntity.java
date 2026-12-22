package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_refund")
public class PayRefundEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String refundNo;
    private Long orderId;
    private String orderNo;
    private Long userId;
    private Integer amount;
    private String reason;
    private Integer status;
    private Integer refundChannel;
    private String thirdRefundNo;
    private Long operatorId;
    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime refundedAt;
    private OffsetDateTime updatedAt;
}
