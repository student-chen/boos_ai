package com.bossai.application.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class InterviewCreateRequest {
    private Long applicationId;
    private Integer round;
    private Integer interviewType;
    private String startTime;
    private Integer durationMin;
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String meetingUrl;
    private String contactName;
    private String contactPhone;
    private Long interviewerId;
    private String remark;
}
