package com.bossai.search.mapper;

import com.bossai.search.dto.SearchQuery;
import com.bossai.search.vo.AggRowVO;
import com.bossai.search.vo.DictItemVO;
import com.bossai.search.vo.RegionVO;
import com.bossai.search.vo.SearchJobVO;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface SearchMapper {

    List<SearchJobVO> search(@Param("q") SearchQuery q, @Param("categoryIds") List<Long> categoryIds,
                             @Param("experienceCodes") List<String> experienceCodes, @Param("degreeCodes") List<String> degreeCodes,
                             @Param("industryCodes") List<String> industryCodes, @Param("scaleCodes") List<String> scaleCodes,
                             @Param("stageCodes") List<String> stageCodes, @Param("benefitsJson") String benefitsJson,
                             @Param("pubDays") Integer pubDays, @Param("lat") BigDecimal lat, @Param("lng") BigDecimal lng,
                             @Param("offset") int offset, @Param("limit") int limit);

    long countSearch(@Param("q") SearchQuery q, @Param("categoryIds") List<Long> categoryIds,
                     @Param("experienceCodes") List<String> experienceCodes, @Param("degreeCodes") List<String> degreeCodes,
                     @Param("industryCodes") List<String> industryCodes, @Param("scaleCodes") List<String> scaleCodes,
                     @Param("stageCodes") List<String> stageCodes, @Param("benefitsJson") String benefitsJson,
                     @Param("pubDays") Integer pubDays, @Param("lat") BigDecimal lat, @Param("lng") BigDecimal lng);

    List<AggRowVO> selectAggRows(@Param("q") SearchQuery q, @Param("categoryIds") List<Long> categoryIds,
                                 @Param("experienceCodes") List<String> experienceCodes, @Param("degreeCodes") List<String> degreeCodes,
                                 @Param("industryCodes") List<String> industryCodes, @Param("scaleCodes") List<String> scaleCodes,
                                 @Param("stageCodes") List<String> stageCodes, @Param("benefitsJson") String benefitsJson,
                                 @Param("pubDays") Integer pubDays, @Param("lat") BigDecimal lat, @Param("lng") BigDecimal lng);

    List<SearchJobVO> selectSimilar(@Param("categoryId") Long categoryId, @Param("cityCode") String cityCode,
                                    @Param("excludeId") Long excludeId, @Param("limit") int limit);

    List<SearchJobVO> selectRecommend(@Param("cityCode") String cityCode, @Param("intentCity") String intentCity,
                                      @Param("intentCategoryId") Long intentCategoryId,
                                      @Param("offset") int offset, @Param("limit") int limit);

    long countRecommend(@Param("cityCode") String cityCode);

    List<Long> selectCategoryFamily(@Param("id") Long id);

    List<String> suggestJobTitles(@Param("prefix") String prefix, @Param("cityCode") String cityCode, @Param("limit") int limit);

    List<String> suggestCategories(@Param("prefix") String prefix, @Param("limit") int limit);

    List<String> selectHotWords(@Param("limit") int limit);

    List<RegionVO> selectRegions();

    List<DictItemVO> selectDictItems();

    Map<String, Object> selectSourceJob(@Param("id") Long id);

    Map<String, Object> selectIntent(@Param("userId") Long userId);
}
