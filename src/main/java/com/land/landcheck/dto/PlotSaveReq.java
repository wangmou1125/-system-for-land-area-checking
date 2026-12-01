package com.land.landcheck.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 新增或编辑地块的请求参数。
 */
@Data
public class PlotSaveReq {
    private Long id;
    private String plotCode;
    private String villageGroup;
    private Long farmerId;
    private String ownerName;
    private String ownerPhone;
    private String landType;
    private BigDecimal confirmArea;
    private String coords;
    private String address;
    private String remark;
    private String changeReason;
}
