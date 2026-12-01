package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 导入批次实体，对应 area_check_batch 表，记录一次 GeoJSON 导入的文件名、数量与异常统计。
 */
@Data
@TableName("area_check_batch")
public class AreaCheckBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String batchCode;
    private String batchName;
    private Integer plotCount;
    private Integer abnormalCount;
    private Long importerId;
    private LocalDateTime importTime;
    private String remark;
}
