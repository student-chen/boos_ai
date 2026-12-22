package com.bossai.resume.dto;

import lombok.Data;

@Data
public class AttachmentRequest {
    private Long fileId;
    private String fileName;
    private String objectKey;
    private String fileType;
    private Integer fileSize;
}
