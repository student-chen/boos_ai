package com.bossai.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.resume.entity.ResumeViewLogEntity;
import com.bossai.resume.mapper.row.ViewLogRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ViewLogMapper extends BaseMapper<ResumeViewLogEntity> {

    int countRecent(@Param("resumeOwnerId") Long resumeOwnerId, @Param("viewerId") Long viewerId,
                    @Param("viewType") int viewType, @Param("freeDays") int freeDays);

    int countTodayViewed(@Param("viewerId") Long viewerId);

    List<ViewLogRow> selectViews(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);

    long countViews(@Param("userId") Long userId);
}
