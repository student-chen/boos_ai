package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_asset_log")
public class PayAssetLogEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer userRole;
    private Integer assetType;
    private Integer changeAmount;
    private Integer balanceAfter;
    private String bizType;
    private String bizId;
    private String remark;
    private OffsetDateTime createdAt;
}
