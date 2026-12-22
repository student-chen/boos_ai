package com.bossai.notification.mapper.row;

import lombok.Data;

@Data
public class UserSettingRow {
    private Integer notifyIm;
    private Integer notifyPush;
    private Integer notifySms;
    private Integer notifyMarketing;
}
