package com.land.landcheck.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 异议工单回复实体，对应 feedback_reply 表。
 */
@Data
@TableName("feedback_reply")
public class FeedbackReply {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ticketId;
    private Long userId;
    private String userName;
    private String content;
    private LocalDateTime createTime;
}
