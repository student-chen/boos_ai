package com.bossai.user.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface FeedbackMapper {

    Long insertFeedback(@Param("userId") Long userId, @Param("userRole") int userRole,
                        @Param("content") String content, @Param("images") String images,
                        @Param("contact") String contact);

    long countByUser(@Param("userId") Long userId);

    List<Map<String, Object>> selectByUser(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);

    Map<String, Object> selectById(@Param("id") Long id);
}
