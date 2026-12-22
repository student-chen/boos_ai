package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_view_log")
public class ResumeViewLogEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private Long userId;
    private Long viewerId;
    private Long companyId;
    private Long jobId;
    private Integer viewType;
    private OffsetDateTime createdAt;
}
