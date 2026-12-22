package com.bossai.notification.mapper;

import com.bossai.notification.mapper.row.UserSettingRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface LookupMapper {

    UserSettingRow selectUserSetting(@Param("userId") Long userId);

    String selectUserPhoneCipher(@Param("userId") Long userId);

    List<Long> selectAllUserIds();

    List<Long> selectNormalUserIds();

    List<Long> selectRecruiterUserIds();
}
