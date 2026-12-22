package com.bossai.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.application.entity.CandidateFavoriteEntity;
import com.bossai.application.mapper.row.FavoriteRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface CandidateFavoriteMapper extends BaseMapper<CandidateFavoriteEntity> {

    CandidateFavoriteEntity selectByRecruiterAndUser(@Param("recruiterId") Long recruiterId, @Param("userId") Long userId);

    List<FavoriteRow> selectList(@Param("recruiterId") Long recruiterId, @Param("offset") int offset, @Param("limit") int limit);

    long countByRecruiter(@Param("recruiterId") Long recruiterId);
}
