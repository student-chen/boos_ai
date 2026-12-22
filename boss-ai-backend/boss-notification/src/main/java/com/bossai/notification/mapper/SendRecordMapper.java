package com.bossai.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.notification.entity.SendRecordEntity;
import org.apache.ibatis.annotations.Param;

public interface SendRecordMapper extends BaseMapper<SendRecordEntity> {

    long countByBiz(@Param("templateCode") String templateCode, @Param("bizType") String bizType, @Param("bizId") String bizId);

    int deleteOlderThan(@Param("days") int days, @Param("limit") int limit);
}
