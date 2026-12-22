package com.bossai.resume.dto;

import lombok.Data;

@Data
public class IntentionRequest {
    private String cityCode;
    private Long categoryId;
    private Integer salaryMin;
    private Integer salaryMax;
    private Integer jobType;
    private Object isDefaultRaw;

    public Integer getIsDefault() {
        if (isDefaultRaw instanceof Boolean) {
            return ((Boolean) isDefaultRaw) ? 1 : 0;
        }
        if (isDefaultRaw instanceof Number) {
            return ((Number) isDefaultRaw).intValue();
        }
        return null;
    }

    public void setIsDefault(Object v) {
        this.isDefaultRaw = v;
    }
}
