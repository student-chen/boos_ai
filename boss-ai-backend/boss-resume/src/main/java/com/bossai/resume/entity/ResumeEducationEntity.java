package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_education")
public class ResumeEducationEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private String school;
    private String major;
    private String degreeCode;
    private String startYm;
    private String endYm;
    private String description;
    private Integer sort;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
