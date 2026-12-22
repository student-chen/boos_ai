package com.bossai.job.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_company")
public class JobCompanyEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String shortName;
    private String logo;
    private String industryCode;
    private String scaleCode;
    private String stageCode;
    private String cityCode;
    private String districtCode;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String intro;
    private String benefits;
    private String photoUrls;
    private Integer verifyStatus;
    private String verifyRemark;
    private OffsetDateTime verifiedAt;
    private Integer status;
    private Long createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
