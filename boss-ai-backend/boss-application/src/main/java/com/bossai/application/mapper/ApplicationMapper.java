package com.bossai.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.application.entity.ApplicationEntity;
import com.bossai.application.mapper.row.ApplicationRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface ApplicationMapper extends BaseMapper<ApplicationEntity> {

    ApplicationEntity selectByJobAndUser(@Param("jobId") Long jobId, @Param("userId") Long userId);

    List<ApplicationRow> selectRecruiterList(@Param("companyId") Long companyId, @Param("status") Integer status,
                                             @Param("jobId") Long jobId, @Param("source") Integer source,
                                             @Param("keyword") String keyword, @Param("startDate") String startDate,
                                             @Param("endDate") String endDate, @Param("offset") int offset, @Param("limit") int limit);

    long countRecruiterList(@Param("companyId") Long companyId, @Param("status") Integer status,
                            @Param("jobId") Long jobId, @Param("source") Integer source,
                            @Param("keyword") String keyword, @Param("startDate") String startDate,
                            @Param("endDate") String endDate);

    List<java.util.Map<String, Object>> countByStatus(@Param("companyId") Long companyId);

    int countTodayNew(@Param("companyId") Long companyId);

    List<java.util.Map<String, Object>> countApplyTrend(@Param("companyId") Long companyId, @Param("startDate") String startDate);

    List<java.util.Map<String, Object>> countInterviewTrend(@Param("companyId") Long companyId, @Param("startDate") String startDate);

    List<java.util.Map<String, Object>> rankingByRecruiter(@Param("companyId") Long companyId);
}
