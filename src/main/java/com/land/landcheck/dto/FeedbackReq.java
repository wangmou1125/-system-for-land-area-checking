package com.land.landcheck.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 提交异议反馈的请求参数。
 */
@Data
public class FeedbackReq {
    @NotNull(message = "请选择反馈地块")
    private Long plotId;

    @NotBlank(message = "请填写反馈标题")
    @Size(max = 150, message = "反馈标题不能超过 150 个字符")
    private String title;

    @Size(max = 2000, message = "问题描述不能超过 2000 个字符")
    private String content;

    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    private String contactPhone;

    @Size(max = 9, message = "最多上传 9 张图片")
    private List<String> images;
}
