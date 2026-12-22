package com.bossai.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.payment.entity.PayUserAssetEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface UserAssetMapper extends BaseMapper<PayUserAssetEntity> {

    int upsertIncrease(@Param("userId") Long userId, @Param("userRole") Integer userRole,
                       @Param("assetType") Integer assetType, @Param("amount") Integer amount);

    int deduct(@Param("userId") Long userId, @Param("userRole") Integer userRole,
               @Param("assetType") Integer assetType, @Param("amount") Integer amount);

    Integer selectBalance(@Param("userId") Long userId, @Param("userRole") Integer userRole, @Param("assetType") Integer assetType);

    List<PayUserAssetEntity> selectByUser(@Param("userId") Long userId, @Param("userRole") Integer userRole);
}
