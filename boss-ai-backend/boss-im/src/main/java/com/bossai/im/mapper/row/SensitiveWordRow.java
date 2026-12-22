package com.bossai.im.mapper.row;

import lombok.Data;

@Data
public class SensitiveWordRow {
    private String word;
    private Integer wordType;
    private Integer action;
}
