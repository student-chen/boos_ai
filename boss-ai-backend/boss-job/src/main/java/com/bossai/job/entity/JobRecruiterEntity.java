package com.bossai.job.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_user.u_recruiter")
public class JobRecruiterEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long companyId;
    private String realName;
    private String positionTitle;
    private String workEmail;
    private Integer workEmailVerified;
    private Integer verifyStatus;
    private Integer status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
