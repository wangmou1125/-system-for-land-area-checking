package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 行政区划实体，对应 region 表，支持省/市/县/镇/村五级。
 */
@Data
@TableName("region")
public class Region {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long parentId;
    private String regionName;
    private String regionCode;
    private Integer level;
    private Integer sort;
    private Integer status;
    private LocalDateTime createTime;
}
