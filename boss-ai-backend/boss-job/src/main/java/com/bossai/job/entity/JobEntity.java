package com.bossai.job.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("boss_job.job")
public class JobEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String jobNo;
    private Long companyId;
    private Long recruiterId;
    private Long publisherId;
    private String title;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer salaryMonths;
    private String cityCode;
    private String districtCode;
    private String businessArea;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String experienceCode;
    private String degreeCode;
    private Integer jobType;
    private Integer headcount;
    private String description;
    private String benefits;
    private Integer status;
    @TableField(updateStrategy = FieldStrategy.IGNORED)
    private String auditRemark;
    private OffsetDateTime onlineAt;
    private OffsetDateTime expireAt;
    private OffsetDateTime refreshAt;
    private OffsetDateTime topUntil;
    private OffsetDateTime urgentUntil;
    private Integer viewCount;
    private Integer chatCount;
    private Integer applyCount;
    private Integer favoriteCount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
