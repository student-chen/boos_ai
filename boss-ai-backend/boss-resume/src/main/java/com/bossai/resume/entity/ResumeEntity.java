package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume")
public class ResumeEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    private Integer completeness;
    private Integer isOpen;
    private OffsetDateTime topUntil;
    private OffsetDateTime refreshedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
