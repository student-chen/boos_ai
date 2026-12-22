package com.bossai.resume.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

@Data
@TableName("boss_resume.resume_attachment")
public class ResumeAttachmentEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long resumeId;
    private Long userId;
    private Long fileId;
    private String fileName;
    private String objectKey;
    private String fileType;
    private Integer fileSize;
    private Integer parseStatus;
    private String parsedText;
    private Integer isDefault;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
