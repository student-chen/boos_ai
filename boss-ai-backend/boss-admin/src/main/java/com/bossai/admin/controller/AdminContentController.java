package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.service.PushTaskService;
import com.bossai.admin.support.AdminSupport;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import com.bossai.common.security.HtmlSanitizer;
import com.bossai.common.web.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminContentController {

    private final AdminSupport support;
    private final PushTaskService pushTaskService;

    // ------------------------------------------------------------------ Banner

    @GetMapping("/banners")
    @RequirePerm("cms:banner:list")
    public Result<Map<String, Object>> banners(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("position", AdminSupport.str(q, "position"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.content.banners_count", "admin.content.banners_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/banners")
    @RequirePerm("cms:banner:edit")
    public Result<Map<String, Object>> createBanner(@RequestBody Map<String, Object> b) {
        Long id = support.xmlInsert("admin.content.createBanner_2", AdminSupport.require(b, "title", "标题"), AdminSupport.strOr(b, "position", "home"), AdminSupport.require(b, "imageUrl", "图片"), AdminSupport.intVal(b, "linkType", 0), AdminSupport.strOr(b, "linkValue", ""), AdminSupport.str(b, "cityCode"), AdminSupport.intVal(b, "sort", 0), parseTs(AdminSupport.str(b, "startAt")), parseTs(AdminSupport.str(b, "endAt")), AdminSupport.intVal(b, "status", 0), UserContext.requireUserId());
        return Result.ok(support.xmlOne("admin.content.createBanner_1", id));
    }

    @PutMapping("/banners/{id}")
    @RequirePerm("cms:banner:edit")
    public Result<Map<String, Object>> updateBanner(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.content.requireBanner", id, "Banner 不存在");
        support.xmlUpdate("admin.content.updateBanner_2", AdminSupport.str(b, "title"), AdminSupport.str(b, "position"), AdminSupport.str(b, "imageUrl"), AdminSupport.intVal(b, "linkType"), AdminSupport.str(b, "linkValue"), AdminSupport.str(b, "cityCode"), AdminSupport.intVal(b, "sort"), parseTs(AdminSupport.str(b, "startAt")), parseTs(AdminSupport.str(b, "endAt")), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.content.updateBanner_1", id));
    }

    @PutMapping("/banners/{id}/status")
    @RequirePerm("cms:banner:edit")
    public Result<Map<String, Object>> bannerStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.content.requireBanner", id, "Banner 不存在");
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.content.bannerStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.content.bannerStatus_1", id));
    }

    @DeleteMapping("/banners/{id}")
    @RequirePerm("cms:banner:edit")
    public Result<Void> deleteBanner(@PathVariable Long id) {
        requireRow("admin.content.requireBanner", id, "Banner 不存在");
        support.xmlUpdate("admin.content.deleteBanner_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 热词

    @GetMapping("/hot-words")
    @RequirePerm("cms:hotword:list")
    public Result<Map<String, Object>> hotWords(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.content.hotWords_count", "admin.content.hotWords_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/hot-words")
    @RequirePerm("cms:hotword:edit")
    public Result<Map<String, Object>> createHotWord(@RequestBody Map<String, Object> b) {
        String word = AdminSupport.require(b, "word", "热词");
        if (support.xmlCount("admin.content.createHotWord_3", word) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "热词已存在");
        }
        Long id = support.xmlInsert("admin.content.createHotWord_2", word, AdminSupport.intVal(b, "sort", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.content.createHotWord_1", id));
    }

    @PutMapping("/hot-words/sort")
    @RequirePerm("cms:hotword:edit")
    public Result<Map<String, Object>> sortHotWords(@RequestBody Map<String, Object> b) {
        Object idsObj = b.get("ids");
        if (!(idsObj instanceof List)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "ids 必须为数组");
        }
        int i = 1;
        for (Object o : (List<?>) idsObj) {
            Long id = AdminSupport.longVal(o);
            if (id != null) {
                support.xmlUpdate("admin.content.sortHotWords_1", i++, id);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("updated", i - 1);
        return Result.ok(out);
    }

    @PutMapping("/hot-words/{id}")
    @RequirePerm("cms:hotword:edit")
    public Result<Map<String, Object>> updateHotWord(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.content.updateHotWord_3", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "热词不存在");
        }
        support.xmlUpdate("admin.content.updateHotWord_2", AdminSupport.str(b, "word"), AdminSupport.intVal(b, "sort"), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.content.updateHotWord_1", id));
    }

    @PutMapping("/hot-words/{id}/status")
    @RequirePerm("cms:hotword:edit")
    public Result<Map<String, Object>> hotWordStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.content.hotWordStatus_3", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "热词不存在");
        }
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.content.hotWordStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.content.hotWordStatus_1", id));
    }

    @DeleteMapping("/hot-words/{id}")
    @RequirePerm("cms:hotword:edit")
    public Result<Void> deleteHotWord(@PathVariable Long id) {
        if (support.xmlCount("admin.content.deleteHotWord_2", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "热词不存在");
        }
        support.xmlUpdate("admin.content.deleteHotWord_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 文章

    @GetMapping("/articles")
    @RequirePerm("cms:article:list")
    public Result<Map<String, Object>> articles(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("category", AdminSupport.str(q, "category"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.content.articles_count", "admin.content.articles_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/articles/{id}")
    @RequirePerm("cms:article:list")
    public Result<Map<String, Object>> articleDetail(@PathVariable Long id) {
        Map<String, Object> row = support.xmlOne("admin.content.articleDetail_1", id);
        if (row == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        if (row.get("content") != null) {
            row.put("content", sanitizeHtml(String.valueOf(row.get("content"))));
        }
        return Result.ok(row);
    }

    @PostMapping("/articles")
    @RequirePerm("cms:article:edit")
    public Result<Map<String, Object>> createArticle(@RequestBody Map<String, Object> b) {
        int status = AdminSupport.intVal(b, "status", 0);
        Long id = support.xmlInsert("admin.content.createArticle_2", AdminSupport.require(b, "title", "标题"), AdminSupport.strOr(b, "category", "news"), AdminSupport.strOr(b, "coverUrl", ""), AdminSupport.strOr(b, "summary", ""), sanitizeHtml(AdminSupport.require(b, "content", "内容")), AdminSupport.strOr(b, "author", "平台运营"), status, AdminSupport.intVal(b, "isTop", 0), status == 1 ? Timestamp.valueOf(LocalDateTime.now()) : null, UserContext.requireUserId());
        return Result.ok(support.xmlOne("admin.content.createArticle_1", id));
    }

    @PutMapping("/articles/{id}")
    @RequirePerm("cms:article:edit")
    public Result<Map<String, Object>> updateArticle(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        Map<String, Object> cur = support.xmlOne("admin.content.updateArticle_3", id);
        if (cur == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        String content = AdminSupport.str(b, "content");
        support.xmlUpdate("admin.content.updateArticle_2", AdminSupport.str(b, "title"), AdminSupport.str(b, "category"), AdminSupport.str(b, "coverUrl"), AdminSupport.str(b, "summary"), content == null ? null : sanitizeHtml(content), AdminSupport.str(b, "author"), AdminSupport.intVal(b, "isTop"), id);
        return Result.ok(support.xmlOne("admin.content.updateArticle_1", id));
    }

    @PostMapping("/articles/{id}/publish")
    @RequirePerm("cms:article:edit")
    public Result<Map<String, Object>> publishArticle(@PathVariable Long id) {
        if (support.xmlCount("admin.content.publishArticle_3", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        support.xmlUpdate("admin.content.publishArticle_2", id);
        return Result.ok(support.xmlOne("admin.content.publishArticle_1", id));
    }

    @PostMapping("/articles/{id}/offline")
    @RequirePerm("cms:article:edit")
    public Result<Map<String, Object>> offlineArticle(@PathVariable Long id) {
        if (support.xmlCount("admin.content.offlineArticle_3", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        support.xmlUpdate("admin.content.offlineArticle_2", id);
        return Result.ok(support.xmlOne("admin.content.offlineArticle_1", id));
    }

    @DeleteMapping("/articles/{id}")
    @RequirePerm("cms:article:edit")
    public Result<Void> deleteArticle(@PathVariable Long id) {
        if (support.xmlCount("admin.content.deleteArticle_2", id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        support.xmlUpdate("admin.content.deleteArticle_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ FAQ

    @GetMapping("/faqs")
    @RequirePerm("cms:faq:list")
    public Result<Map<String, Object>> faqs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("category", AdminSupport.str(q, "category"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.content.faqs_count", "admin.content.faqs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/faqs")
    @RequirePerm("cms:faq:list")
    public Result<Map<String, Object>> createFaq(@RequestBody Map<String, Object> b) {
        Long id = support.xmlInsert("admin.content.createFaq_2", AdminSupport.require(b, "question", "问题"), AdminSupport.require(b, "answer", "答案"), AdminSupport.strOr(b, "category", "common"), AdminSupport.intVal(b, "sort", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.content.createFaq_1", id));
    }

    @PutMapping("/faqs/{id}")
    @RequirePerm("cms:faq:list")
    public Result<Map<String, Object>> updateFaq(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.content.requireFaq", id, "FAQ 不存在");
        support.xmlUpdate("admin.content.updateFaq_2", AdminSupport.str(b, "question"), AdminSupport.str(b, "answer"), AdminSupport.str(b, "category"), AdminSupport.intVal(b, "sort"), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.content.updateFaq_1", id));
    }

    @DeleteMapping("/faqs/{id}")
    @RequirePerm("cms:faq:list")
    public Result<Void> deleteFaq(@PathVariable Long id) {
        requireRow("admin.content.requireFaq", id, "FAQ 不存在");
        support.xmlUpdate("admin.content.deleteFaq_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 推送公告（落库 boss_ops.sys_push_task）

    @SuppressWarnings("unchecked")
    @GetMapping("/push/tasks")
    @RequirePerm("cms:push:list")
    public Result<Map<String, Object>> pushTasks(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        Map<String, Object> page = support.pageXml("admin.content.pushTasks_count", "admin.content.pushTasks_list",
                params, AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize"));
        Object listObj = page.get("list");
        if (listObj instanceof List) {
            for (Object o : (List<?>) listObj) {
                if (o instanceof Map) {
                    Map<String, Object> row = (Map<String, Object>) o;
                    Integer st = AdminSupport.intVal(row, "status");
                    row.put("statusText", PushTaskService.statusText(st));
                }
            }
        }
        return Result.ok(page);
    }

    @GetMapping("/push/tasks/{id}")
    @RequirePerm("cms:push:list")
    public Result<Map<String, Object>> pushTaskDetail(@PathVariable Long id) {
        return Result.ok(pushTaskService.detail(id));
    }

    @PostMapping("/push/tasks")
    @RequirePerm("cms:push:send")
    public Result<Map<String, Object>> createPush(@RequestBody Map<String, Object> b) {
        return Result.ok(pushTaskService.create(b));
    }

    @PostMapping("/push/tasks/{id}/cancel")
    @RequirePerm("cms:push:send")
    public Result<Map<String, Object>> cancelPush(@PathVariable Long id) {
        return Result.ok(pushTaskService.cancel(id));
    }

    // ------------------------------------------------------------------ 工具

    private void requireRow(String countStatement, Long id, String msg) {
        if (support.xmlCount(countStatement, id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, msg);
        }
    }

    private static String sanitizeHtml(String html) {
        return HtmlSanitizer.sanitize(html == null ? "" : html);
    }

    private static Timestamp parseTs(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        try {
            String v = s.trim().replace('T', ' ');
            if (v.length() == 10) {
                v = v + " 00:00:00";
            }
            if (v.length() == 16) {
                v = v + ":00";
            }
            return Timestamp.valueOf(v);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "时间格式不合法");
        }
    }
}
