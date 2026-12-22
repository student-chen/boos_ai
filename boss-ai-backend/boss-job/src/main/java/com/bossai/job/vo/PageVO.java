package com.bossai.job.vo;

import lombok.Data;

import java.util.List;

@Data
public class PageVO<T> {
    private List<T> list;
    private long total;
    private int pageNum;
    private int pageSize;
    private boolean hasMore;

    public static <T> PageVO<T> of(List<T> list, long total, int pageNum, int pageSize) {
        PageVO<T> p = new PageVO<>();
        p.list = list;
        p.total = total;
        p.pageNum = pageNum;
        p.pageSize = pageSize;
        p.hasMore = (long) pageNum * pageSize < total;
        return p;
    }
}
