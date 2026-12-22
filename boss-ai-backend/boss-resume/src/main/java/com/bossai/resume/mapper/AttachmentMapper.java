package com.bossai.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.resume.entity.ResumeAttachmentEntity;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AttachmentMapper extends BaseMapper<ResumeAttachmentEntity> {

    int clearDefault(@Param("resumeId") Long resumeId);

    int setDefault(@Param("id") Long id);

    int updateParse(@Param("id") Long id, @Param("parseStatus") int parseStatus, @Param("parsedText") String parsedText);

    List<Long> selectResumeIdsWithAttachment(@Param("resumeIds") List<Long> resumeIds);
}
