package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 核查任务流转日志实体，对应 verify_task_log 表。
 */
@Data
@TableName("verify_task_log")
public class VerifyTaskLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long operatorId;
    private String action;
    private String content;
    private LocalDateTime createTime;
}
