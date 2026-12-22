package com.bossai.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.im.entity.UserBlockEntity;
import com.bossai.im.mapper.row.BlockRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface UserBlockMapper extends BaseMapper<UserBlockEntity> {

    UserBlockEntity selectByUserAndBlocked(@Param("userId") Long userId, @Param("blockedUserId") Long blockedUserId);

    int deleteByUserAndBlocked(@Param("userId") Long userId, @Param("blockedUserId") Long blockedUserId);

    long countByUser(@Param("userId") Long userId);

    List<BlockRow> selectBlockList(@Param("userId") Long userId, @Param("limit") int limit, @Param("offset") int offset);
}
