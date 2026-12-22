package com.bossai.application.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Data
@TableName("boss_application.app_interview")
public class InterviewEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String interviewNo;
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long recruiterId;
    private Long userId;
    private Long interviewerId;
    private Integer round;
    private Integer interviewType;
    private OffsetDateTime startTime;
    private Integer durationMin;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String meetingUrl;
    private String contactName;
    private String contactPhoneCipher;
    private Integer status;
    private String declineReason;
    private String rescheduleRemark;
    private OffsetDateTime rescheduleTime;
    private String remark;
    @TableField("remind_24h_at")
    private OffsetDateTime remind24hAt;
    @TableField("remind_1h_at")
    private OffsetDateTime remind1hAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
