package com.bossai.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.notification.entity.TemplateEntity;
import org.apache.ibatis.annotations.Param;

public interface TemplateMapper extends BaseMapper<TemplateEntity> {

    TemplateEntity selectByCode(@Param("code") String code);

    TemplateEntity selectByCodeAndChannel(@Param("code") String code, @Param("channel") Integer channel);
}
