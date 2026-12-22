package com.bossai.auth.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

@Data
public class MenuVO {
    private Long id;
    private Long parentId;
    private Integer menuType;
    private String name;
    private String path;
    private String component;
    private String perms;
    private String icon;
    private Integer sort;
    private Integer visible;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<MenuVO> children;
}
