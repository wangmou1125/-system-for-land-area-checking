package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块实体，对应 plot 表。
 *
 * <p>同时保存“确权登记面积”与“实测面积”，由业务层计算差值和差异率；
 * 几何边界以 GeoJSON 文本存储，另存中心点便于地图快速定位。</p>
 */
@Data
@TableName("plot")
public class Plot {

    /**
     * 主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 地块编号，全局唯一 */
    private String plotCode;

    /** 所属村（region 表主键） */
    private Long regionId;

    /** 村组名称，用于按村统计与筛选 */
    private String villageGroup;

    /** 权属农户（farmer 表主键） */
    private Long farmerId;

    /** 权属人姓名（冗余字段，便于列表展示） */
    private String ownerName;

    /** 权属人电话 */
    private String ownerPhone;

    /** 地类，如旱地、水田 */
    private String landType;

    /** 确权登记面积（亩） */
    private BigDecimal confirmArea;

    /** 实测面积（亩），由拐点坐标计算 */
    private BigDecimal measuredArea;

    /** 面积差（亩）= 实测 - 确权 */
    private BigDecimal diffArea;

    /** 差异率（%）= 面积差 / 确权面积 × 100 */
    private BigDecimal diffRate;

    /** 面积状态：NORMAL 一致 / ABNORMAL 异常 / UNMEASURED 待实测 */
    private String areaStatus;

    /** 是否与其他地块重叠：1 是，0 否 */
    private Integer overlapFlag;

    /** 重叠冲突说明，包含对方编号、面积与占比 */
    private String overlapInfo;

    /** GeoJSON 几何边界 */
    private String geom;

    /** 中心点经度 */
    private BigDecimal centerLng;

    /** 中心点纬度 */
    private BigDecimal centerLat;

    /** 地块地址 */
    private String address;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：1 已删除，0 正常 */
    private Integer isDeleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
