package com.bossai.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.application.entity.InterviewEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface InterviewMapper extends BaseMapper<InterviewEntity> {

    List<InterviewEntity> selectByApplication(@Param("applicationId") Long applicationId);

    List<InterviewEntity> selectUserList(@Param("userId") Long userId, @Param("status") Integer status,
                                         @Param("offset") int offset, @Param("limit") int limit);

    long countUserList(@Param("userId") Long userId, @Param("status") Integer status);

    List<InterviewEntity> selectRecruiterList(@Param("companyId") Long companyId, @Param("status") Integer status,
                                              @Param("jobId") Long jobId, @Param("startDate") String startDate,
                                              @Param("endDate") String endDate, @Param("offset") int offset, @Param("limit") int limit);

    long countRecruiterList(@Param("companyId") Long companyId, @Param("status") Integer status,
                            @Param("jobId") Long jobId, @Param("startDate") String startDate,
                            @Param("endDate") String endDate);

    List<InterviewEntity> selectRemind1h();

    List<InterviewEntity> selectRemind24h();

    int markRemind1h(@Param("id") Long id);

    int markRemind24h(@Param("id") Long id);

    int autoCompleteExpired();
}
