package com.bossai.job.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.job.dto.JobQuery;
import com.bossai.job.dto.RecruiterJobQuery;
import com.bossai.job.entity.JobEntity;
import com.bossai.job.vo.CompanyCardVO;
import com.bossai.job.vo.CompanySearchItemVO;
import com.bossai.job.vo.JobDetailVO;
import com.bossai.job.vo.JobListItemVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface JobMapper extends BaseMapper<JobEntity> {

    List<JobListItemVO> selectPublicPage(@Param("q") JobQuery q, @Param("categoryIds") List<Long> categoryIds,
                                         @Param("offset") int offset, @Param("limit") int limit);

    long countPublic(@Param("q") JobQuery q, @Param("categoryIds") List<Long> categoryIds);

    JobDetailVO selectJobDetail(@Param("id") Long id, @Param("onlyOnline") boolean onlyOnline);

    CompanyCardVO selectCompanyCard(@Param("id") Long id);

    List<CompanySearchItemVO> searchCompanies(@Param("keyword") String keyword, @Param("limit") int limit);

    List<JobListItemVO> selectFavoritePage(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);

    long countFavorites(@Param("userId") Long userId);

    List<JobListItemVO> selectBrowsePage(@Param("userId") Long userId, @Param("offset") int offset, @Param("limit") int limit);

    long countBrowse(@Param("userId") Long userId);

    List<JobListItemVO> selectRecruiterPage(@Param("q") RecruiterJobQuery q, @Param("categoryIds") List<Long> categoryIds,
                                            @Param("companyId") Long companyId, @Param("recruiterId") Long recruiterId,
                                            @Param("mine") boolean mine, @Param("offset") int offset, @Param("limit") int limit);

    long countRecruiter(@Param("q") RecruiterJobQuery q, @Param("categoryIds") List<Long> categoryIds,
                        @Param("companyId") Long companyId, @Param("recruiterId") Long recruiterId, @Param("mine") boolean mine);

    int incrView(@Param("id") Long id);

    int addFavoriteCount(@Param("id") Long id, @Param("delta") int delta);

    List<Long> selectOnlineIdsByCompany(@Param("companyId") Long companyId);

    int offlineExcess(@Param("id") Long id);

    long countCompanyAudits(@Param("companyId") Long companyId);

    List<Long> selectExpireDueIds(@Param("limit") int limit);

    int expireJob(@Param("id") Long id);
}
