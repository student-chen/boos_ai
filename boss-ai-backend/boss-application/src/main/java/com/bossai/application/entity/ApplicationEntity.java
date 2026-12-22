package com.bossai.application.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_application.app_application")
public class ApplicationEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String applicationNo;
    private Long jobId;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Long resumeId;
    private Integer source;
    private Integer status;
    private String greeting;
    private OffsetDateTime appliedAt;
    private OffsetDateTime viewedAt;
    private OffsetDateTime statusUpdatedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
