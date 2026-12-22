package com.bossai.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.application.entity.StatusLogEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface StatusLogMapper extends BaseMapper<StatusLogEntity> {

    List<StatusLogEntity> selectTimeline(@Param("applicationId") Long applicationId);
}
