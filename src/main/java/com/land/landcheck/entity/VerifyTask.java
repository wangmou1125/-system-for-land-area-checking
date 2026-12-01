package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("verify_task")
public class VerifyTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskCode;
    private String taskName;
    private Long plotId;
    private Long inspectorId;
    private String taskType;
    private String status;
    private LocalDate planDate;
    private LocalDateTime finishTime;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
