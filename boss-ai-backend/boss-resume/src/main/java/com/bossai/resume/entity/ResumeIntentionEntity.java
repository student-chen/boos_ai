package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_intention")
public class ResumeIntentionEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private String cityCode;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer jobType;
    private Integer isDefault;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
