package com.bossai.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.notification.entity.DeviceEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface DeviceMapper extends BaseMapper<DeviceEntity> {

    DeviceEntity selectByUserAndDevice(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    List<DeviceEntity> selectPushableByUser(@Param("userId") Long userId);

    int updateOnRegister(@Param("id") Long id, @Param("userRole") Integer userRole, @Param("platform") String platform,
                         @Param("cid") String cid, @Param("appVersion") String appVersion);

    int deleteByUserAndDevice(@Param("userId") Long userId, @Param("deviceId") String deviceId);

    int deleteByUserAndCid(@Param("userId") Long userId, @Param("cid") String cid);
}
