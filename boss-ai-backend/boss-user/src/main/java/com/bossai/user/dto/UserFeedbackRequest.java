package com.bossai.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class UserFeedbackRequest {
    @NotBlank(message = "反馈内容不能为空")
    @Size(max = 1000, message = "反馈内容最多 1000 字")
    private String content;
    @Size(max = 6, message = "图片最多 6 张")
    private List<String> images;
    @Size(max = 100, message = "联系方式最多 100 字")
    private String contact;
}
