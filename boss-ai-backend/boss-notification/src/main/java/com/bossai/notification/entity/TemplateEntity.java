package com.bossai.notification.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_notification.ntc_template")
public class TemplateEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private Integer channel;
    private String titleTpl;
    private String contentTpl;
    private String thirdTplId;
    private Integer status;
    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
