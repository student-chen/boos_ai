package com.bossai.application.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.application.entity.InterviewFeedbackEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface InterviewFeedbackMapper extends BaseMapper<InterviewFeedbackEntity> {

    List<InterviewFeedbackEntity> selectByInterview(@Param("interviewId") Long interviewId);

    InterviewFeedbackEntity selectOneBy(@Param("interviewId") Long interviewId, @Param("interviewerId") Long interviewerId);
}
