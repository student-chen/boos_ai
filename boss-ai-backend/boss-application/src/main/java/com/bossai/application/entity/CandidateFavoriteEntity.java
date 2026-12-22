package com.bossai.application.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_application.app_candidate_favorite")
public class CandidateFavoriteEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Long jobId;
    private String note;
    private String tags;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
