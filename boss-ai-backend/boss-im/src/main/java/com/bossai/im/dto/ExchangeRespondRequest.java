package com.bossai.im.dto;

import lombok.Data;

@Data
public class ExchangeRespondRequest {
    private Boolean agree;
    private String phone;
    private String wechat;
    private String remark;
}
