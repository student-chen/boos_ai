package com.bossai.application.dto;

import lombok.Data;

import java.util.List;

@Data
public class FavoriteRequest {
    private Long userId;
    private Long jobId;
    private String note;
    private List<String> tags;
}
