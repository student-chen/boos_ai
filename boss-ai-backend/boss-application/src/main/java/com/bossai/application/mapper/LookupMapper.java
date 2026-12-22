package com.bossai.application.mapper;

import com.bossai.application.mapper.row.*;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface LookupMapper {

    JobRow selectJob(@Param("id") Long id);

    int incrementJobApplyCount(@Param("id") Long id);

    CompanyRow selectCompany(@Param("id") Long id);

    RecruiterRow selectRecruiterByUserId(@Param("userId") Long userId);

    RecruiterRow selectRecruiterById(@Param("id") Long id);

    UserRow selectUser(@Param("userId") Long userId);

    ProfileRow selectProfile(@Param("userId") Long userId);

    ResumeRow selectResumeByUserId(@Param("userId") Long userId);

    ResumeRow selectResumeById(@Param("id") Long id);

    List<Map<String, Object>> selectIntentions(@Param("resumeId") Long resumeId);

    List<Map<String, Object>> selectWorks(@Param("resumeId") Long resumeId);

    List<Map<String, Object>> selectProjects(@Param("resumeId") Long resumeId);

    List<Map<String, Object>> selectEducations(@Param("resumeId") Long resumeId);

    List<Map<String, Object>> selectSkills(@Param("resumeId") Long resumeId);

    List<Map<String, Object>> selectAttachments(@Param("resumeId") Long resumeId);

    List<String> selectSkillNames(@Param("resumeId") Long resumeId);

    java.time.OffsetDateTime selectLastChatAt(@Param("userId") Long userId, @Param("recruiterId") Long recruiterId);

    int countTodayApplied(@Param("userId") Long userId);

    List<DictRow> selectDictItems();

    List<CategoryRow> selectCategories();

    List<Map<String, Object>> selectRegionNames(@Param("codes") List<String> codes);

    String selectNickname(@Param("userId") Long userId);
}
