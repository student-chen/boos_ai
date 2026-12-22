package com.bossai.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.resume.entity.ResumeEntity;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

public interface ResumeMapper extends BaseMapper<ResumeEntity> {

    ResumeEntity selectByUserId(@Param("userId") Long userId);

    int updateCompleteness(@Param("id") Long id, @Param("completeness") int completeness);

    int touchRefreshed(@Param("id") Long id);

    int extendTop(@Param("id") Long id, @Param("days") int days);

    int countTopByTypeSince(@Param("userId") Long userId, @Param("topType") int topType, @Param("since") OffsetDateTime since);

    int insertTopLog(@Param("resumeId") Long resumeId, @Param("userId") Long userId, @Param("topType") int topType,
                     @Param("topUntil") OffsetDateTime topUntil);
}
