package com.bossai.job.vo;

import com.bossai.job.entity.JobAuditLogEntity;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
public class JobDetailVO extends JobListItemVO {
    private String address;
    private BigDecimal lng;
    private BigDecimal lat;
    private String description;
    private String auditRemark;
    private OffsetDateTime onlineAt;
    private CompanyCardVO company;
    private RecruiterCardVO recruiter;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<JobAuditLogEntity> auditLogs;
}
