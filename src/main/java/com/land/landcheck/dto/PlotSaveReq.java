package com.land.landcheck.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增或编辑地块的请求参数。
 */
@Data
public class PlotSaveReq {
    private Long id;

    @Size(max = 50, message = "地块编号不能超过 50 个字符")
    private String plotCode;

    @Size(max = 100, message = "村组不能超过 100 个字符")
    private String villageGroup;

    private Long farmerId;

    @Size(max = 50, message = "权属人姓名不能超过 50 个字符")
    private String ownerName;

    @Size(max = 20, message = "联系电话不能超过 20 个字符")
    private String ownerPhone;

    @Size(max = 30, message = "地类不能超过 30 个字符")
    private String landType;

    @DecimalMin(value = "0", message = "确权面积不能为负数")
    private BigDecimal confirmArea;

    @Size(max = 20000, message = "拐点坐标过长")
    private String coords;

    @Size(max = 200, message = "地址不能超过 200 个字符")
    private String address;

    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;

    @Size(max = 500, message = "变更原因不能超过 500 个字符")
    private String changeReason;
}
