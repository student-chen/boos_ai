package com.bossai.job.vo;

import lombok.Data;

@Data
public class JobQuotaVO {
    private Integer onlineCount;
    private Integer onlineLimit;
    private Integer draftCount;
    private Boolean canRefreshFree;
    private Integer refreshUsedToday;
    private Integer refreshDaily;
    private Integer refreshRemaining;
    private Boolean vip;
    private Boolean advancedSearch;
}
