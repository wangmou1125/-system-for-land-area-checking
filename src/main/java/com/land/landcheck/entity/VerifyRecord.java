package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 核查记录实体，对应 verify_record 表，保存实测面积、差值、差异率与结论。
 */
@Data
@TableName("verify_record")
public class VerifyRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long plotId;
    private Long inspectorId;
    private BigDecimal measuredArea;
    private BigDecimal confirmArea;
    private BigDecimal diffArea;
    private BigDecimal diffRate;
    private Integer isAbnormal;
    private String conclusion;
    private LocalDate verifyDate;
    private String remark;
    private LocalDateTime createTime;
}
