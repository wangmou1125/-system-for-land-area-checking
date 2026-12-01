package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("plot")
public class Plot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String plotCode;
    private Long regionId;
    private String villageGroup;
    private Long farmerId;
    private String ownerName;
    private String ownerPhone;
    private String landType;
    private BigDecimal confirmArea;
    private BigDecimal measuredArea;
    private BigDecimal diffArea;
    private BigDecimal diffRate;
    private String areaStatus;
    private Integer overlapFlag;
    private String overlapInfo;
    private String geom;
    private BigDecimal centerLng;
    private BigDecimal centerLat;
    private String address;
    private String remark;
    private Integer isDeleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
