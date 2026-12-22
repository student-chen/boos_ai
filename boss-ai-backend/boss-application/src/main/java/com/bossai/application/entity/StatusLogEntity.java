package com.bossai.application.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_application.app_status_log")
public class StatusLogEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long applicationId;
    private Integer fromStatus;
    private Integer toStatus;
    private Long operatorId;
    private Integer operatorRole;
    private String remark;
    private OffsetDateTime createdAt;
}
