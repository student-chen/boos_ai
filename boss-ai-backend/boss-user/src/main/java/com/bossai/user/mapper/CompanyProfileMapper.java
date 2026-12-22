package com.bossai.user.mapper;

import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface CompanyProfileMapper {

    Map<String, Object> selectProfile(@Param("companyId") Long companyId);

    Long insertCompany(@Param("name") String name, @Param("shortName") String shortName, @Param("logo") String logo,
                       @Param("industryCode") String industryCode, @Param("scaleCode") String scaleCode,
                       @Param("stageCode") String stageCode, @Param("cityCode") String cityCode,
                       @Param("districtCode") String districtCode, @Param("address") String address,
                       @Param("intro") String intro, @Param("website") String website,
                       @Param("benefits") String benefits, @Param("photoUrls") String photoUrls,
                       @Param("verifyStatus") Integer verifyStatus, @Param("createdBy") Long createdBy);

    int updateProfile(@Param("companyId") Long companyId, @Param("name") String name, @Param("shortName") String shortName,
                      @Param("logo") String logo, @Param("industryCode") String industryCode,
                      @Param("scaleCode") String scaleCode, @Param("stageCode") String stageCode,
                      @Param("cityCode") String cityCode, @Param("districtCode") String districtCode,
                      @Param("address") String address, @Param("intro") String intro, @Param("website") String website,
                      @Param("benefits") String benefits, @Param("photoUrls") String photoUrls);

    int updateVerifyMeta(@Param("companyId") Long companyId, @Param("businessLicenseNo") String businessLicenseNo,
                         @Param("businessLicenseUrl") String businessLicenseUrl, @Param("legalPerson") String legalPerson,
                         @Param("registeredCapital") String registeredCapital, @Param("foundedDate") String foundedDate,
                         @Param("verifyStatus") Integer verifyStatus, @Param("verifyRemark") String verifyRemark);

    int updateCompanyVerifyStatus(@Param("companyId") Long companyId, @Param("verifyStatus") Integer verifyStatus,
                                  @Param("verifyRemark") String verifyRemark);

    int updateRecruiterVerify(@Param("companyId") Long companyId, @Param("verifyStatus") Integer verifyStatus);

    Long insertAudit(@Param("companyId") Long companyId, @Param("submitBy") Long submitBy,
                     @Param("snapshot") String snapshot);

    int updatePendingAuditSnapshot(@Param("companyId") Long companyId, @Param("snapshot") String snapshot);

    List<Map<String, Object>> selectAudits(@Param("companyId") Long companyId);
}
