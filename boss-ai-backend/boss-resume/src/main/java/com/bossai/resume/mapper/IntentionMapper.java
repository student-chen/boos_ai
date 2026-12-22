package com.bossai.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.resume.entity.ResumeIntentionEntity;
import com.bossai.resume.mapper.row.IntentionBrief;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IntentionMapper extends BaseMapper<ResumeIntentionEntity> {

    int clearDefault(@Param("resumeId") Long resumeId);

    List<IntentionBrief> selectDefaultBriefs(@Param("resumeIds") List<Long> resumeIds);
}
