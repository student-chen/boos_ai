package com.bossai.job.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_job.job_refresh_log")
public class JobRefreshLogEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long jobId;
    private Long recruiterId;
    private Integer refreshType;
    private OffsetDateTime createdAt;
}
