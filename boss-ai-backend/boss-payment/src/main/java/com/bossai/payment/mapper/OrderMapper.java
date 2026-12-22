package com.bossai.payment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.payment.entity.PayOrderEntity;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

public interface OrderMapper extends BaseMapper<PayOrderEntity> {

    PayOrderEntity selectByOrderNo(@Param("orderNo") String orderNo);

    PayOrderEntity selectByIdem(@Param("userId") Long userId, @Param("idemKey") String idemKey);

    int casPaid(@Param("id") Long id, @Param("payNo") String payNo, @Param("paidAt") OffsetDateTime paidAt,
                @Param("payChannel") Integer payChannel);

    int casPayFailed(@Param("id") Long id);

    int casCancel(@Param("id") Long id);

    int casClose(@Param("id") Long id);

    int closeExpired();

    int casRefunded(@Param("id") Long id);
}
