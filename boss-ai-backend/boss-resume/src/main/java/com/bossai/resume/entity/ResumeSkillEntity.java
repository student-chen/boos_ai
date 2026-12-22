package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_skill")
public class ResumeSkillEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private String skillName;
    private Integer level;
    private Integer sort;
    private OffsetDateTime createdAt;
}
