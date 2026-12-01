package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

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
