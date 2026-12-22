package com.bossai.resume.dto;

import lombok.Data;

import java.util.List;

@Data
public class SkillsRequest {
    private List<SkillItem> skills;
}
