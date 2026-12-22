package com.bossai.im.dto;

import lombok.Data;

@Data
public class ExchangeRequest {
    private String phone;
    private String wechat;
    private String remark;
}
