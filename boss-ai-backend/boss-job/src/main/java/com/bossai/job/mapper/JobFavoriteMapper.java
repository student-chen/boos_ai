package com.bossai.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.job.entity.JobFavoriteEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface JobFavoriteMapper extends BaseMapper<JobFavoriteEntity> {

    int insertIgnore(@Param("userId") Long userId, @Param("jobId") Long jobId);

    List<Long> selectJobIds(@Param("userId") Long userId);
}
