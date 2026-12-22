package com.bossai.auth.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class SmsSendVO {
    private int expireSeconds;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String mockCode;
}
