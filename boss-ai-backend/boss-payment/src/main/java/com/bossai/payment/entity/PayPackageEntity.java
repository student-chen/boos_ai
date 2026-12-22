package com.bossai.payment.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_payment.pay_package")
public class PayPackageEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private Integer userType;
    private Integer packageType;
    private Integer price;
    private Integer originalPrice;
    private Integer durationDays;
    private Integer quantity;
    private String grantConfig;
    private String icon;
    private String description;
    private Integer sort;
    private Integer status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
