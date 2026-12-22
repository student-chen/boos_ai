package com.bossai.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.notification.entity.NotificationEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface NotificationMapper extends BaseMapper<NotificationEntity> {

    List<NotificationEntity> selectListByFilter(@Param("userId") Long userId, @Param("userRole") Integer userRole,
                                                @Param("type") Integer type, @Param("isRead") Integer isRead,
                                                @Param("limit") int limit, @Param("offset") int offset);

    long countByFilter(@Param("userId") Long userId, @Param("userRole") Integer userRole,
                       @Param("type") Integer type, @Param("isRead") Integer isRead);

    List<Map<String, Object>> countUnreadByType(@Param("userId") Long userId, @Param("userRole") Integer userRole);

    int markReadByIds(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    int markReadAll(@Param("userId") Long userId, @Param("userRole") Integer userRole, @Param("type") Integer type);

    int deleteOlderThan(@Param("days") int days, @Param("limit") int limit);
}
