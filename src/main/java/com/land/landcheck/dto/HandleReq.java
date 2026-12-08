package com.land.landcheck.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 办结异议工单的请求参数，包含处理状态与处理结果。
 */
@Data
public class HandleReq {
    private Long handlerId;

    @NotBlank(message = "请选择办结方式")
    @Pattern(regexp = "DONE|REJECTED", message = "办结方式不正确")
    private String status;

    @NotBlank(message = "请填写处理结果")
    @Size(max = 1000, message = "处理结果不能超过 1000 个字符")
    private String result;
}
