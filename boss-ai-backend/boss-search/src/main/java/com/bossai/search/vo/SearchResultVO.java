package com.bossai.search.vo;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class SearchResultVO {
    private List<SearchJobVO> list;
    private long total;
    private int pageNum;
    private int pageSize;
    private boolean hasNext;
    private Map<String, Object> aggregations;
}
