package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 核查员档案实体，对应 inspector 表，记录所属单位与职务。
 */
@Data
@TableName("inspector")
public class Inspector {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String inspectorName;
    private String phone;
    private String orgName;
    private String jobTitle;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
