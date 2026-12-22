package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_user_asset")
public class PayUserAssetEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer userRole;
    private Integer assetType;
    private Integer balance;
    private OffsetDateTime updatedAt;
}
