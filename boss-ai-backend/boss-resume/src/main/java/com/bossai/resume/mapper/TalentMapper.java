package com.bossai.resume.mapper;

import com.bossai.resume.mapper.row.CandidateRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface TalentMapper {

    List<CandidateRow> search(@Param("selfUserId") Long selfUserId, @Param("blockedJson") String blockedJson,
                              @Param("keyword") String keyword, @Param("cityCode") String cityCode,
                              @Param("experienceCodes") List<String> experienceCodes, @Param("degreeCodes") List<String> degreeCodes,
                              @Param("salaryMin") Integer salaryMin, @Param("salaryMax") Integer salaryMax,
                              @Param("jobStatus") Integer jobStatus, @Param("activeDays") Integer activeDays,
                              @Param("gender") Integer gender, @Param("hasAttachment") Boolean hasAttachment,
                              @Param("hasWork") Boolean hasWork, @Param("schoolKeyword") String schoolKeyword,
                              @Param("companyKeyword") String companyKeyword, @Param("majorKeyword") String majorKeyword,
                              @Param("categoryIds") List<Long> categoryIds, @Param("offset") int offset, @Param("limit") int limit);

    long count(@Param("selfUserId") Long selfUserId, @Param("blockedJson") String blockedJson,
               @Param("keyword") String keyword, @Param("cityCode") String cityCode,
               @Param("experienceCodes") List<String> experienceCodes, @Param("degreeCodes") List<String> degreeCodes,
               @Param("salaryMin") Integer salaryMin, @Param("salaryMax") Integer salaryMax,
               @Param("jobStatus") Integer jobStatus, @Param("activeDays") Integer activeDays,
               @Param("gender") Integer gender, @Param("hasAttachment") Boolean hasAttachment,
               @Param("hasWork") Boolean hasWork, @Param("schoolKeyword") String schoolKeyword,
               @Param("companyKeyword") String companyKeyword, @Param("majorKeyword") String majorKeyword,
               @Param("categoryIds") List<Long> categoryIds);

    List<CandidateRow> selectPool(@Param("selfUserId") Long selfUserId, @Param("blockedJson") String blockedJson, @Param("limit") int limit);
}
