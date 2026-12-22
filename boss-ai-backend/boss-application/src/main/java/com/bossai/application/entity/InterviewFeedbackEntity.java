package com.bossai.application.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_application.app_interview_feedback")
public class InterviewFeedbackEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long interviewId;
    private Long interviewerId;
    private Integer result;
    private Integer rating;
    private String comment;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
