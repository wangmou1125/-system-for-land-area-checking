package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 农户档案实体，对应 farmer 表，关联登录账号与所属村组。
 */
@Data
@TableName("farmer")
public class Farmer {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String farmerName;
    private String phone;
    private String idCard;
    private String gender;
    private String villageGroup;
    private Long regionId;
    private String address;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
