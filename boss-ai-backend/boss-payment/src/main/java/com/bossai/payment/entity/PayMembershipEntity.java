package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_membership")
public class PayMembershipEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer userRole;
    private Integer vipLevel;
    private Long packageId;
    private Long orderId;
    private OffsetDateTime startAt;
    private OffsetDateTime endAt;
    private Integer status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
