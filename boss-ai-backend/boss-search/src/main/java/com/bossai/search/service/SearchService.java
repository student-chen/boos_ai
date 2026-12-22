package com.bossai.search.service;

import com.bossai.common.cache.CacheStore;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.web.UserContext;
import com.bossai.search.dto.SearchQuery;
import com.bossai.search.mapper.SearchMapper;
import com.bossai.search.vo.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class SearchService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZONE);
    private static final String HOT_CACHE_KEY = "boss:search:hot-words";
    private static final String HISTORY_KEY_PREFIX = "boss:search:history:";
    private static final long HISTORY_TTL_SECONDS = 30L * 24 * 3600;
    private static final List<String> DEFAULT_HOT = Arrays.asList("Java开发", "前端开发", "产品经理", "新媒体运营", "销售");

    private final SearchMapper mapper;
    private final CacheStore cacheStore;
    private final ObjectMapper objectMapper;

    @Value("${boss.search.history-max:20}")
    private int historyMax;
    @Value("${boss.search.similar-limit:8}")
    private int similarLimit;
    @Value("${boss.search.hot-cache-seconds:300}")
    private int hotCacheSeconds;

    public SearchResultVO search(SearchQuery q) {
        int pn = normalizePageNum(q.getPageNum());
        int ps = normalizePageSize(q.getPageSize());
        String keyword = clean(q.getKeyword());
        q.setKeyword(keyword);
        if ("distance".equals(q.getSort()) && (q.getLat() == null || q.getLng() == null)) {
            q.setSort("comprehensive");
        }
        List<Long> categoryIds = q.getCategoryId() == null ? null : mapper.selectCategoryFamily(q.getCategoryId());
        List<String> expCodes = splitCsv(q.getExperienceCodes());
        List<String> degCodes = splitCsv(q.getDegreeCodes());
        List<String> indCodes = splitCsv(q.getIndustryCodes());
        List<String> scaleCodes = splitCsv(q.getScaleCodes());
        List<String> stageCodes = splitCsv(q.getStageCodes());
        String benefitsJson = toJsonArray(splitCsv(q.getBenefits()));
        Integer pubDays = parsePubDays(q.getPubTime());
        BigDecimal lat = q.getLat();
        BigDecimal lng = q.getLng();

        List<SearchJobVO> rows = mapper.search(q, categoryIds, expCodes, degCodes, indCodes, scaleCodes, stageCodes,
                benefitsJson, pubDays, lat, lng, (pn - 1) * ps, ps);
        long total = mapper.countSearch(q, categoryIds, expCodes, degCodes, indCodes, scaleCodes, stageCodes,
                benefitsJson, pubDays, lat, lng);
        List<AggRowVO> aggRows = mapper.selectAggRows(q, categoryIds, expCodes, degCodes, indCodes, scaleCodes, stageCodes,
                benefitsJson, pubDays, lat, lng);

        Map<String, String> regionMap = regionMap();
        Map<String, String> dictMap = dictMap();
        enrich(rows, keyword, regionMap, dictMap);

        SearchResultVO res = new SearchResultVO();
        res.setList(rows);
        res.setTotal(total);
        res.setPageNum(pn);
        res.setPageSize(ps);
        res.setHasNext((long) pn * ps < total);
        res.setAggregations(buildAggregations(aggRows, regionMap, dictMap));

        Long userId = UserContext.getUserId();
        if (userId != null && keyword != null) {
            saveHistory(userId, keyword);
        }
        return res;
    }

    public List<Map<String, String>> suggest(String prefix, String cityCode) {
        String p = clean(prefix);
        List<Map<String, String>> res = new ArrayList<>();
        if (p == null) {
            return res;
        }
        Set<String> seen = new HashSet<>();
        for (String t : mapper.suggestJobTitles(p, clean(cityCode), 5)) {
            addSuggest(res, seen, t, "job");
        }
        for (String t : mapper.suggestCategories(p, 3)) {
            addSuggest(res, seen, t, "category");
        }
        for (String t : hotWords()) {
            if (t != null && t.toLowerCase().contains(p.toLowerCase())) {
                addSuggest(res, seen, t, "hot");
            }
        }
        return res;
    }

    public List<String> hotWords() {
        String cached = cacheStore.get(HOT_CACHE_KEY);
        if (StringUtils.hasText(cached)) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<String>>() {});
            } catch (Exception ignored) {
            }
        }
        List<String> words = mapper.selectHotWords(20);
        if (words == null || words.isEmpty()) {
            words = new ArrayList<>(DEFAULT_HOT);
        }
        try {
            cacheStore.set(HOT_CACHE_KEY, objectMapper.writeValueAsString(words), hotCacheSeconds);
        } catch (Exception ignored) {
        }
        return words;
    }

    public List<SearchJobVO> similar(Long jobId) {
        Map<String, Object> src = mapper.selectSourceJob(jobId);
        if (src == null) {
            return new ArrayList<>();
        }
        Long categoryId = ((Number) src.get("category_id")).longValue();
        String cityCode = (String) src.get("city_code");
        List<SearchJobVO> rows = mapper.selectSimilar(categoryId, cityCode, jobId, similarLimit);
        enrich(rows, null, regionMap(), dictMap());
        return rows;
    }

    public Map<String, Object> recommend(Integer pageNum, Integer pageSize, String cityCode) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        Long userId = UserContext.getUserId();
        String intentCity = null;
        Long intentCategoryId = null;
        List<String> trace = new ArrayList<>();
        if (userId != null) {
            Map<String, Object> intent = mapper.selectIntent(userId);
            if (intent != null) {
                intentCity = (String) intent.get("city_code");
                Object catId = intent.get("category_id");
                if (catId instanceof Number) {
                    intentCategoryId = ((Number) catId).longValue();
                }
                trace.add("intention_match");
            }
        }
        String cityFilter = intentCity != null ? null : clean(cityCode);
        List<SearchJobVO> rows = mapper.selectRecommend(cityFilter, intentCity, intentCategoryId, (pn - 1) * ps, ps);
        long total = mapper.countRecommend(cityFilter);
        enrich(rows, null, regionMap(), dictMap());
        if (trace.isEmpty()) {
            trace.add(cityFilter != null ? "city_hot" : "hot");
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("list", rows);
        res.put("total", total);
        res.put("pageNum", pn);
        res.put("pageSize", ps);
        res.put("hasNext", (long) pn * ps < total);
        res.put("recallTrace", trace);
        return res;
    }

    public Map<String, Object> behaviors(Map<String, Object> body) {
        Object events = body == null ? null : body.get("events");
        if (!(events instanceof List)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "events 必须为数组");
        }
        List<?> list = (List<?>) events;
        if (list.size() > 50) {
            throw new BizException(ErrorCode.BAD_REQUEST, "单次最多上报 50 条行为事件");
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("accepted", list.size());
        return res;
    }

    public List<Map<String, Object>> getHistory() {
        Long userId = UserContext.requireUserId();
        String raw = cacheStore.get(HISTORY_KEY_PREFIX + userId);
        if (!StringUtils.hasText(raw)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void clearHistory() {
        cacheStore.delete(HISTORY_KEY_PREFIX + UserContext.requireUserId());
    }

    private void saveHistory(Long userId, String keyword) {
        List<Map<String, Object>> list = getHistoryByUser(userId);
        list.removeIf(m -> keyword.equals(m.get("keyword")));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("keyword", keyword);
        item.put("searchedAt", OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        list.add(0, item);
        if (list.size() > historyMax) {
            list = new ArrayList<>(list.subList(0, historyMax));
        }
        try {
            cacheStore.set(HISTORY_KEY_PREFIX + userId, objectMapper.writeValueAsString(list), HISTORY_TTL_SECONDS);
        } catch (Exception ignored) {
        }
    }

    private List<Map<String, Object>> getHistoryByUser(Long userId) {
        String raw = cacheStore.get(HISTORY_KEY_PREFIX + userId);
        if (!StringUtils.hasText(raw)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private Map<String, String> regionMap() {
        Map<String, String> map = new HashMap<>();
        for (RegionVO r : mapper.selectRegions()) {
            map.put(r.getCode(), r.getName());
        }
        return map;
    }

    private Map<String, String> dictMap() {
        Map<String, String> map = new HashMap<>();
        for (DictItemVO d : mapper.selectDictItems()) {
            map.put(d.getDictType() + ":" + d.getDictValue(), d.getDictLabel());
        }
        return map;
    }

    private void enrich(List<SearchJobVO> rows, String keyword, Map<String, String> regionMap, Map<String, String> dictMap) {
        OffsetDateTime now = OffsetDateTime.now();
        for (SearchJobVO r : rows) {
            r.setBenefits(parseList(r.getBenefitsRaw()));
            r.setSalaryText(salaryText(r.getSalaryMin(), r.getSalaryMax(), r.getSalaryMonths()));
            r.setCityName(regionMap.getOrDefault(r.getCityCode(), r.getCityCode()));
            if (StringUtils.hasText(r.getDistrictCode())) {
                r.setDistrictName(regionMap.getOrDefault(r.getDistrictCode(), r.getDistrictCode()));
            }
            r.setExperienceText(label(dictMap, "experience", r.getExperienceCode(), "经验不限"));
            r.setDegreeText(label(dictMap, "degree", r.getDegreeCode(), "学历不限"));
            List<String> tags = new ArrayList<>();
            if (r.getTopUntil() != null && r.getTopUntil().isAfter(now)) {
                tags.add("置顶");
            }
            if (r.getUrgentUntil() != null && r.getUrgentUntil().isAfter(now)) {
                tags.add("急聘");
            }
            r.setTags(tags);
            if (r.getRefreshAtTime() != null) {
                r.setRefreshAt(DT.format(r.getRefreshAtTime()));
            }
            SearchJobVO.CompanyVO c = new SearchJobVO.CompanyVO();
            c.setCompanyId(r.getCompanyId());
            c.setName(r.getCompanyName());
            c.setShortName(r.getCompanyShortName());
            c.setLogo(r.getCompanyLogo());
            c.setIndustryText(dictOrCode(dictMap, "industry", r.getIndustryCode()));
            c.setScaleText(dictOrCode(dictMap, "company_scale", r.getScaleCode()));
            c.setStageText(dictOrCode(dictMap, "company_stage", r.getStageCode()));
            r.setCompany(c);
            SearchJobVO.RecruiterVO rc = new SearchJobVO.RecruiterVO();
            rc.setName(r.getRecruiterName());
            rc.setTitle(r.getRecruiterTitle());
            rc.setAvatar(r.getRecruiterAvatar());
            OffsetDateTime last = r.getRecruiterLastActive();
            rc.setOnline(last != null && Duration.between(last, now).toMinutes() <= 10);
            rc.setActiveText(activeText(last, now));
            r.setRecruiter(rc);
            if (keyword != null) {
                SearchJobVO.HighlightVO h = new SearchJobVO.HighlightVO();
                h.setTitle(highlight(r.getTitle(), keyword));
                r.setHighlight(h);
            }
        }
    }

    private Map<String, Object> buildAggregations(List<AggRowVO> rows, Map<String, String> regionMap, Map<String, String> dictMap) {
        Map<String, Integer> cityCount = new LinkedHashMap<>();
        Map<String, Integer> expCount = new LinkedHashMap<>();
        Map<String, Integer> salaryCount = new LinkedHashMap<>();
        String[] buckets = {"10K以下", "10-20K", "20-30K", "30-50K", "50K以上"};
        for (String b : buckets) {
            salaryCount.put(b, 0);
        }
        for (AggRowVO r : rows) {
            if (r.getCityCode() != null) {
                cityCount.merge(r.getCityCode(), 1, Integer::sum);
            }
            if (r.getExperienceCode() != null) {
                expCount.merge(r.getExperienceCode(), 1, Integer::sum);
            }
            int avg = ((r.getSalaryMin() == null ? 0 : r.getSalaryMin()) + (r.getSalaryMax() == null ? 0 : r.getSalaryMax())) / 2;
            String bucket = avg < 10000 ? "10K以下" : avg < 20000 ? "10-20K" : avg < 30000 ? "20-30K" : avg < 50000 ? "30-50K" : "50K以上";
            salaryCount.merge(bucket, 1, Integer::sum);
        }
        List<Map<String, Object>> cities = new ArrayList<>();
        cityCount.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(10).forEach(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", e.getKey());
            m.put("name", regionMap.getOrDefault(e.getKey(), e.getKey()));
            m.put("count", e.getValue());
            cities.add(m);
        });
        List<Map<String, Object>> experiences = new ArrayList<>();
        expCount.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("code", e.getKey());
            m.put("label", label(dictMap, "experience", e.getKey(), "经验不限"));
            m.put("count", e.getValue());
            experiences.add(m);
        });
        List<Map<String, Object>> salaryRanges = new ArrayList<>();
        for (String b : buckets) {
            int cnt = salaryCount.getOrDefault(b, 0);
            if (cnt > 0) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("label", b);
                m.put("count", cnt);
                salaryRanges.add(m);
            }
        }
        Map<String, Object> agg = new LinkedHashMap<>();
        agg.put("cities", cities);
        agg.put("salaryRanges", salaryRanges);
        agg.put("experiences", experiences);
        return agg;
    }

    private static String salaryText(Integer min, Integer max, Integer months) {
        if (min == null || max == null) {
            return "面议";
        }
        return fmtK(min) + "-" + fmtK(max) + "·" + (months == null ? 12 : months) + "薪";
    }

    private static String fmtK(int n) {
        return n >= 1000 ? Math.round(n / 1000.0) + "K" : n + "";
    }

    private static String label(Map<String, String> dict, String type, String code, String fallback) {
        if (code == null || code.isEmpty()) {
            return fallback;
        }
        String v = dict.get(type + ":" + code);
        if (v == null) {
            return "0".equals(code) ? fallback : code;
        }
        if ("0".equals(code) && "不限".equals(v)) {
            return fallback;
        }
        return v;
    }

    private static String dictOrCode(Map<String, String> dict, String type, String code) {
        if (!StringUtils.hasText(code)) {
            return "";
        }
        return dict.getOrDefault(type + ":" + code, code);
    }

    private static String activeText(OffsetDateTime last, OffsetDateTime now) {
        if (last == null) {
            return "近期活跃";
        }
        long minutes = Duration.between(last, now).toMinutes();
        if (minutes <= 10) {
            return "刚刚活跃";
        }
        if (minutes < 60) {
            return minutes + "分钟前活跃";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "小时前活跃";
        }
        long days = hours / 24;
        if (days <= 7) {
            return days + "天前活跃";
        }
        return "长期未活跃";
    }

    private static String highlight(String title, String keyword) {
        if (title == null || keyword == null || keyword.isEmpty()) {
            return title;
        }
        String escaped = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String kwEscaped = keyword.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        try {
            Pattern p = Pattern.compile(Pattern.quote(kwEscaped), Pattern.CASE_INSENSITIVE);
            Matcher m = p.matcher(escaped);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                m.appendReplacement(sb, "<em>" + Matcher.quoteReplacement(m.group()) + "</em>");
            }
            m.appendTail(sb);
            return sb.toString();
        } catch (Exception e) {
            return escaped;
        }
    }

    private List<String> parseList(String raw) {
        if (!StringUtils.hasText(raw)) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String toJsonArray(List<String> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (Exception e) {
            return null;
        }
    }

    private static List<String> splitCsv(String csv) {
        List<String> out = new ArrayList<>();
        if (!StringUtils.hasText(csv)) {
            return out;
        }
        for (String s : csv.split(",")) {
            String t = s.trim();
            if (!t.isEmpty() && !out.contains(t)) {
                out.add(t);
            }
        }
        return out;
    }

    private static Integer parsePubDays(String pubTime) {
        if (!StringUtils.hasText(pubTime)) {
            return null;
        }
        switch (pubTime.trim()) {
            case "1d":
                return 1;
            case "3d":
                return 3;
            case "7d":
                return 7;
            case "30d":
                return 30;
            default:
                return null;
        }
    }

    private static void addSuggest(List<Map<String, String>> res, Set<String> seen, String text, String type) {
        if (!StringUtils.hasText(text) || !seen.add(text)) {
            return;
        }
        Map<String, String> m = new LinkedHashMap<>();
        m.put("text", text);
        m.put("type", type);
        res.add(m);
    }

    private static String clean(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static int normalizePageNum(Integer p) {
        return p == null || p < 1 ? 1 : p;
    }

    private static int normalizePageSize(Integer p) {
        if (p == null || p < 1) {
            return 10;
        }
        return Math.min(p, 50);
    }
}
