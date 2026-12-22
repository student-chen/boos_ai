package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_work")
public class ResumeWorkEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private String companyName;
    private String positionTitle;
    private String department;
    private String startYm;
    private String endYm;
    private Integer isCurrent;
    private String description;
    private Integer sort;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
