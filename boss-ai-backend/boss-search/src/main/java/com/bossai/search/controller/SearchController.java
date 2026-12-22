package com.bossai.search.controller;

import com.bossai.common.result.Result;
import com.bossai.search.dto.SearchQuery;
import com.bossai.search.service.SearchService;
import com.bossai.search.vo.SearchJobVO;
import com.bossai.search.vo.SearchResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/search/v1")
@RequiredArgsConstructor
public class SearchController {

    private final SearchService searchService;

    @GetMapping("/jobs")
    public Result<SearchResultVO> jobs(SearchQuery query) {
        return Result.ok(searchService.search(query));
    }

    @GetMapping("/suggest")
    public Result<List<Map<String, String>>> suggest(@RequestParam(required = false) String prefix,
                                                     @RequestParam(required = false) String cityCode) {
        return Result.ok(searchService.suggest(prefix, cityCode));
    }

    @GetMapping("/hot-words")
    public Result<List<String>> hotWords() {
        return Result.ok(searchService.hotWords());
    }

    @GetMapping("/jobs/{id}/similar")
    public Result<List<SearchJobVO>> similar(@PathVariable Long id) {
        return Result.ok(searchService.similar(id));
    }

    @GetMapping("/recommend/jobs")
    public Result<Map<String, Object>> recommend(@RequestParam(required = false) Integer pageNum,
                                                 @RequestParam(required = false) Integer pageSize,
                                                 @RequestParam(required = false) String cityCode) {
        return Result.ok(searchService.recommend(pageNum, pageSize, cityCode));
    }

    @PostMapping("/behaviors")
    public Result<Map<String, Object>> behaviors(@RequestBody Map<String, Object> body) {
        return Result.ok(searchService.behaviors(body));
    }

    @GetMapping("/me/history")
    public Result<List<Map<String, Object>>> history() {
        return Result.ok(searchService.getHistory());
    }

    @DeleteMapping("/me/history")
    public Result<Void> clearHistory() {
        searchService.clearHistory();
        return Result.ok();
    }
}
