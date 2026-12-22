package com.bossai.resume.mapper.row;

import lombok.Data;

@Data
public class SkillBrief {
    private Long resumeId;
    private String skillName;
    private Integer level;
}
