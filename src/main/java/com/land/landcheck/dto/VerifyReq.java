package com.land.landcheck.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 提交核查结果的请求参数。
 */
@Data
public class VerifyReq {
    private Long taskId;

    @NotNull(message = "请选择核查地块")
    private Long plotId;

    @NotNull(message = "请填写实测面积")
    @DecimalMin(value = "0.0001", message = "实测面积必须大于 0")
    private BigDecimal measuredArea;

    @Size(max = 1000, message = "核查结论不能超过 1000 个字符")
    private String conclusion;

    private LocalDate verifyDate;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
