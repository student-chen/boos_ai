package com.bossai.im.mapper;

import com.bossai.im.mapper.row.*;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface LookupMapper {

    JobRow selectJob(@Param("id") Long id);

    int incrementJobChatCount(@Param("id") Long id);

    CompanyRow selectCompany(@Param("id") Long id);

    RecruiterRow selectRecruiterByUserId(@Param("userId") Long userId);

    RecruiterRow selectRecruiterById(@Param("id") Long id);

    UserRow selectUser(@Param("userId") Long userId);

    List<SensitiveWordRow> selectSensitiveWords();

    String selectConfig(@Param("key") String key);

    String selectRegionName(@Param("code") String code);

    java.util.Map<String, Object> selectActivePunishment(@Param("userId") Long userId);
}
