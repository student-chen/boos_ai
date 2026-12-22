package com.bossai.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.resume.entity.ResumeSkillEntity;
import com.bossai.resume.mapper.row.SkillBrief;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface SkillMapper extends BaseMapper<ResumeSkillEntity> {

    List<SkillBrief> selectBriefs(@Param("resumeIds") List<Long> resumeIds);
}
