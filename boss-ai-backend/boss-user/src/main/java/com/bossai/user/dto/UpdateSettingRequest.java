package com.bossai.user.dto;

import lombok.Data;

import javax.validation.constraints.Size;
import java.util.List;

@Data
public class UpdateSettingRequest {
    private Integer hideOnline;
    private Integer resumeVisibility;
    private Integer notifyIm;
    private Integer notifyPush;
    private Integer notifySms;
    private Integer notifyMarketing;
    @Size(max = 500, message = "屏蔽企业数量过多")
    private List<Long> blockedCompanyIds;
}
