package com.bossai.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_company")
public class CompanyEntity {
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
    private String intro;
    private Integer verifyStatus;
    private String verifyRemark;
    private OffsetDateTime verifiedAt;
    private Integer status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
