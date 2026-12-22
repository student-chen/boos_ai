package com.bossai.resume.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class ResumeAggVO {
    private Map<String, Object> resume;
    private BasicVO basic;
    private List<IntentionVO> intentions;
    private List<EducationVO> educations;
    private List<WorkVO> works;
    private List<ProjectVO> projects;
    private List<SkillVO> skills;
    private List<AttachmentVO> attachments;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean coinCharged;
}
