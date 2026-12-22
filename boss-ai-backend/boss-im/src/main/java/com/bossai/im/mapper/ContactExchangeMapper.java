package com.bossai.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.im.entity.ContactExchangeEntity;
import org.apache.ibatis.annotations.Param;

public interface ContactExchangeMapper extends BaseMapper<ContactExchangeEntity> {

    ContactExchangeEntity selectLatestByConv(@Param("convId") Long convId);

    ContactExchangeEntity selectLatestAgreed(@Param("convId") Long convId);

    ContactExchangeEntity selectPending(@Param("convId") Long convId);

    int countTodayByRequester(@Param("requesterId") Long requesterId);

    int updateStatus(@Param("id") Long id, @Param("status") Integer status);
}
