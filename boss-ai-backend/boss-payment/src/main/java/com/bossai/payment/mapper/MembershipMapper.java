package com.bossai.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.payment.entity.PayMembershipEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface MembershipMapper extends BaseMapper<PayMembershipEntity> {

    PayMembershipEntity selectActive(@Param("userId") Long userId, @Param("userRole") Integer userRole);

    List<PayMembershipEntity> selectAllActive();

    int terminateByOrder(@Param("orderId") Long orderId);
}
