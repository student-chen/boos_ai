package com.bossai.file.dto;

import lombok.Data;

@Data
public class PresignUploadRequest {
    private String bizType;
    private String fileName;
    private String contentType;
    private Long size;
}
