package com.bossai.job.vo;

import lombok.Data;

@Data
public class CategoryVO {
    private Long id;
    private Long parentId;
    private String code;
    private String name;
    private Integer level;
    private String icon;
    private Integer sort;
    private java.util.List<CategoryVO> children;
}
