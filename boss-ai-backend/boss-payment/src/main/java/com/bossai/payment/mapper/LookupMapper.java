package com.bossai.payment.mapper;

import org.apache.ibatis.annotations.Param;

public interface LookupMapper {

    String selectConfig(@Param("key") String key);
}
