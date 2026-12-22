package com.bossai.resume.vo;

import lombok.Data;

@Data
public class AttachmentVO {
    private Long id;
    private Long fileId;
    private String fileName;
    private String fileType;
    private Integer fileSize;
    private Integer parseStatus;
    private Integer isDefault;
    private String createdAt;
}
