package com.bossai.file.dto;

import lombok.Data;

@Data
public class PresignConfirmRequest {
    private String objectKey;
    private String fileName;
    private Long size;
}
