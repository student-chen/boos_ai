package com.bossai.user.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class SettingVO {
    private Integer hideOnline;
    private Integer resumeVisibility;
    private Integer notifyIm;
    private Integer notifyPush;
    private Integer notifySms;
    private Integer notifyMarketing;
    private List<Long> blockedCompanyIds = new ArrayList<>();
}
