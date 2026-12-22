package com.bossai.notification.dto;

import lombok.Data;

import java.util.List;

@Data
public class ReadRequest {
    private List<Long> ids;
    private Boolean all;
    private Integer type;
    private Integer userRole;
}
