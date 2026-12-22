package com.bossai.job.dto;

import lombok.Data;

@Data
public class RecruiterJobQuery {
    private Integer status;
    private String keyword;
    private Long categoryId;
    private String scope;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
