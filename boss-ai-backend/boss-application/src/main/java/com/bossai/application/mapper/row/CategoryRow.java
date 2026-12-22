package com.bossai.application.mapper.row;

import lombok.Data;

@Data
public class CategoryRow {
    private Long id;
    private Long parentId;
    private String name;
}
