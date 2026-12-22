package com.bossai.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.payment.entity.PayRefundEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface RefundMapper extends BaseMapper<PayRefundEntity> {

    List<PayRefundEntity> selectByOrderId(@Param("orderId") Long orderId);

    List<PayRefundEntity> selectByOrderNo(@Param("orderNo") String orderNo);

    /** 已占用可退额度的金额（待处理 + 已退款） */
    int sumOccupied(@Param("orderId") Long orderId);

    int sumApproved(@Param("orderId") Long orderId);

    int casApprove(@Param("id") Long id, @Param("remark") String remark,
                   @Param("thirdRefundNo") String thirdRefundNo, @Param("operatorId") Long operatorId);

    int casReject(@Param("id") Long id, @Param("remark") String remark, @Param("operatorId") Long operatorId);
}
