package com.bossai.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.job.entity.JobBrowseHistoryEntity;
import org.apache.ibatis.annotations.Param;

public interface JobBrowseHistoryMapper extends BaseMapper<JobBrowseHistoryEntity> {

    int upsert(@Param("userId") Long userId, @Param("jobId") Long jobId);

    int countToday(@Param("jobId") Long jobId);
}
