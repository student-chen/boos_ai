package com.bossai.application.dto;

import lombok.Data;

@Data
public class FeedbackRequest {
    private Integer result;
    private Integer rating;
    private String comment;
}
