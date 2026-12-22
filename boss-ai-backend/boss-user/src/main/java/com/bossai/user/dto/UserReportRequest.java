package com.bossai.user.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class UserReportRequest {
    @NotNull(message = "举报对象类型不能为空")
    @Min(value = 1, message = "举报对象类型仅支持 1-5")
    @Max(value = 5, message = "举报对象类型仅支持 1-5")
    private Integer targetType;
    @NotNull(message = "举报对象不能为空")
    private Long targetId;
    @NotBlank(message = "请选择举报原因")
    @Size(max = 32, message = "举报原因最长 32 位")
    private String reasonCode;
    @Size(max = 1000, message = "举报描述最多 1000 字")
    private String description;
    @Size(max = 6, message = "证据图片最多 6 张")
    private List<String> evidence;
}
