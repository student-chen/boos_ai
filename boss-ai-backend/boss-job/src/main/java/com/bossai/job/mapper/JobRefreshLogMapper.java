package com.bossai.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.job.entity.JobRefreshLogEntity;
import org.apache.ibatis.annotations.Param;

public interface JobRefreshLogMapper extends BaseMapper<JobRefreshLogEntity> {

    int countToday(@Param("recruiterId") Long recruiterId);
}
