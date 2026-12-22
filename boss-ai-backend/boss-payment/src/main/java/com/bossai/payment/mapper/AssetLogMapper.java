package com.bossai.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.payment.entity.PayAssetLogEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AssetLogMapper extends BaseMapper<PayAssetLogEntity> {

    /** 幂等检查：同 biz_type + biz_id + asset_type 是否已有流水 */
    PayAssetLogEntity selectByBizKey(@Param("bizType") String bizType, @Param("bizId") String bizId,
                                     @Param("assetType") Integer assetType);

    List<PayAssetLogEntity> selectByBiz(@Param("bizType") String bizType, @Param("bizId") String bizId);

    int countByBizUser(@Param("bizType") String bizType, @Param("bizId") String bizId,
                       @Param("userId") Long userId, @Param("userRole") Integer userRole, @Param("assetType") Integer assetType);
}
