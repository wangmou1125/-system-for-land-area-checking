package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 异议工单实体，对应 feedback_ticket 表，状态含待处理、处理中、已完成与已驳回。
 */
@Data
@TableName("feedback_ticket")
public class FeedbackTicket {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String ticketCode;
    private Long plotId;
    private Long farmerId;
    private String title;
    private String content;
    private String contactPhone;
    private String images;
    private String status;
    private Long handlerId;
    private String handleResult;
    private LocalDateTime createTime;
    private LocalDateTime handleTime;
}
