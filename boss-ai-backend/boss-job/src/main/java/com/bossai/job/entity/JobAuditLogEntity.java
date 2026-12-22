package com.bossai.job.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_job.job_audit_log")
public class JobAuditLogEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long jobId;
    private String action;
    private Integer operatorType;
    private Long operatorId;
    private String remark;
    private String snapshot;
    private OffsetDateTime createdAt;
}
