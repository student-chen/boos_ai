package com.bossai.admin.controller;

import com.bossai.admin.support.AdminSupport;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.security.HtmlSanitizer;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1/public")
@RequiredArgsConstructor
public class AdminPublicController {

    private final AdminSupport support;

    @GetMapping("/dicts/{dictType}")
    public Result<List<Map<String, Object>>> dict(@PathVariable String dictType) {
        return Result.ok(support.xmlList("admin.public.dict_1", dictType));
    }

    @GetMapping("/dicts/batch")
    public Result<Map<String, List<Map<String, Object>>>> dictBatch(@RequestParam String types) {
        Map<String, List<Map<String, Object>>> out = new LinkedHashMap<>();
        for (String raw : types.split(",")) {
            String type = raw.trim();
            if (type.isEmpty()) {
                continue;
            }
            out.put(type, support.xmlList("admin.public.dictBatch_1", type));
        }
        return Result.ok(out);
    }

    @GetMapping("/regions")
    public Result<List<Map<String, Object>>> regions(@RequestParam(required = false) String parentCode) {
        if (parentCode == null || parentCode.trim().isEmpty()) {
            return Result.ok(support.xmlList("admin.public.regions_2"));
        }
        return Result.ok(support.xmlList("admin.public.regions_1", parentCode.trim()));
    }

    @GetMapping("/regions/hot")
    public Result<List<Map<String, Object>>> hotRegions() {
        return Result.ok(support.xmlList("admin.public.hotRegions_1"));
    }

    @GetMapping("/hot-words")
    public Result<List<Map<String, Object>>> hotWords() {
        return Result.ok(support.xmlList("admin.public.hotWords_1"));
    }

    @GetMapping("/banners")
    public Result<List<Map<String, Object>>> banners(@RequestParam(required = false) String position) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("position", position == null ? null : position.trim());
        return Result.ok(support.xmlList("admin.public.banners_1", params));
    }

    @GetMapping("/articles")
    public Result<Map<String, Object>> articles(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("category", AdminSupport.str(q, "category"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.public.articles_count", "admin.public.articles_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/articles/{id}")
    public Result<Map<String, Object>> article(@PathVariable Long id) {
        Map<String, Object> row = support.xmlOne("admin.public.article_2", id);
        if (row == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在或已下线");
        }
        support.xmlUpdate("admin.public.article_1", id);
        Object vc = row.get("viewCount");
        row.put("viewCount", (vc instanceof Number ? ((Number) vc).longValue() : 0L) + 1);
        if (row.get("content") != null) {
            row.put("content", HtmlSanitizer.sanitize(String.valueOf(row.get("content"))));
        }
        return Result.ok(row);
    }

    @GetMapping("/faqs")
    public Result<List<Map<String, Object>>> faqs(@RequestParam(required = false) String category) {
        if (category != null && !category.trim().isEmpty()) {
            return Result.ok(support.xmlList("admin.public.faqs_2", category.trim()));
        }
        return Result.ok(support.xmlList("admin.public.faqs_1"));
    }

    @GetMapping("/app-version/latest")
    public Result<Map<String, Object>> latestVersion(@RequestParam(defaultValue = "android") String platform,
                                                     @RequestParam(required = false) Integer versionCode) {
        Map<String, Object> row = support.xmlOne("admin.public.latestVersion_1", platform);
        if (row == null) {
            return Result.ok(new LinkedHashMap<>());
        }
        Object latestCode = row.get("versionCode");
        if (versionCode != null && latestCode instanceof Number && ((Number) latestCode).intValue() <= versionCode) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("hasUpdate", false);
            out.put("latestVersionCode", latestCode);
            return Result.ok(out);
        }
        Map<String, Object> out = new LinkedHashMap<>(row);
        if (versionCode != null) {
            out.put("hasUpdate", true);
        }
        return Result.ok(out);
    }

    @GetMapping("/configs")
    public Result<Map<String, String>> configs(@RequestParam String keys) {
        Map<String, String> out = new LinkedHashMap<>();
        if (keys == null || keys.trim().isEmpty()) {
            return Result.ok(out);
        }
        for (String raw : keys.split(",")) {
            String key = raw.trim();
            if (!key.startsWith("public.")) {
                continue;
            }
            Map<String, Object> row = support.xmlOne("admin.public.configs_1", key);
            if (row != null && row.get("configValue") != null) {
                out.put(key, String.valueOf(row.get("configValue")));
            }
        }
        return Result.ok(out);
    }
}
