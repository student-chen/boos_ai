package com.bossai.notification.dto;

import lombok.Data;

@Data
public class DeviceRegisterRequest {
    private String platform;
    private String deviceId;
    private String cid;
    private String appVersion;
    private Integer userRole;
}
