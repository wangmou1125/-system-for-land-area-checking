package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 地块拐点实体，对应 plot_vertex 表，按序号保存每个拐点坐标。
 */
@Data
@TableName("plot_vertex")
public class PlotVertex {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long plotId;
    private Integer seq;
    private BigDecimal lng;
    private BigDecimal lat;
    private LocalDateTime createTime;
}
