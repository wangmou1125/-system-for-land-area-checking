package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 地块变更留痕实体，对应 plot_change 表，保存变更前后的 JSON 快照。
 */
@Data
@TableName("plot_change")
public class PlotChange {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long plotId;
    private String changeType;
    private String beforeData;
    private String afterData;
    private String reason;
    private Long operatorId;
    private LocalDateTime changeTime;
}
