package com.bossai.user.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.Map;

public interface ReportMapper {

    Long selectTargetOwner(@Param("targetType") int targetType, @Param("targetId") Long targetId);

    long countPendingDuplicate(@Param("reporterId") Long reporterId, @Param("targetType") int targetType,
                               @Param("targetId") Long targetId);

    Long insertReport(@Param("reportNo") String reportNo, @Param("reporterId") Long reporterId,
                      @Param("reporterRole") int reporterRole, @Param("targetType") int targetType,
                      @Param("targetId") Long targetId, @Param("targetOwnerId") Long targetOwnerId,
                      @Param("reasonCode") String reasonCode, @Param("description") String description,
                      @Param("evidence") String evidence);

    Map<String, Object> selectById(@Param("id") Long id);
}
