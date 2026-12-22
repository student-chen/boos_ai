package com.bossai.resume.mapper;

import com.bossai.resume.mapper.row.CategoryRow;
import com.bossai.resume.mapper.row.CompanyRow;
import com.bossai.resume.mapper.row.DictRow;
import com.bossai.resume.mapper.row.JobBrief;
import com.bossai.resume.mapper.row.ProfileRow;
import com.bossai.resume.mapper.row.RecruiterRow;
import com.bossai.resume.mapper.row.UserRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface UserInfoMapper {

    UserRow selectUser(@Param("userId") Long userId);

    ProfileRow selectProfile(@Param("userId") Long userId);

    Map<String, Object> selectSetting(@Param("userId") Long userId);

    int upsertVisibility(@Param("userId") Long userId, @Param("isOpen") int isOpen);

    RecruiterRow selectRecruiter(@Param("userId") Long userId);

    CompanyRow selectCompany(@Param("id") Long id);

    List<CategoryRow> selectCategories();

    List<Map<String, Object>> selectRegionNames(@Param("codes") List<String> codes);

    List<DictRow> selectDictItems();

    Integer selectBalance(@Param("userId") Long userId, @Param("userRole") int userRole, @Param("assetType") int assetType);

    int deductAsset(@Param("userId") Long userId, @Param("userRole") int userRole, @Param("assetType") int assetType, @Param("cost") int cost);

    int insertAssetLog(@Param("userId") Long userId, @Param("userRole") int userRole, @Param("assetType") int assetType,
                       @Param("changeAmount") int changeAmount, @Param("balanceAfter") int balanceAfter,
                       @Param("bizType") String bizType, @Param("bizId") String bizId, @Param("remark") String remark);

    int countActiveMembership(@Param("userId") Long userId, @Param("userRole") int userRole);

    JobBrief selectOnlineJob(@Param("id") Long id, @Param("companyId") Long companyId);

    List<JobBrief> selectOnlineJobs(@Param("companyId") Long companyId);

    int countConversation(@Param("userId") Long userId, @Param("recruiterId") Long recruiterId);

    int countContactAgreed(@Param("userId") Long userId, @Param("recruiterId") Long recruiterId);

    int countApplication(@Param("userId") Long userId, @Param("companyId") Long companyId);
}
