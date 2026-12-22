package com.bossai.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.job.entity.JobRecruiterEntity;
import com.bossai.job.vo.RecruiterCardVO;
import org.apache.ibatis.annotations.Param;

public interface JobRecruiterMapper extends BaseMapper<JobRecruiterEntity> {

    RecruiterCardVO selectCard(@Param("id") Long id);

    JobRecruiterEntity selectByUserId(@Param("userId") Long userId);
}
