package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.FeedbackTicket;
import org.apache.ibatis.annotations.Mapper;

/**
 * 异议工单表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface FeedbackTicketMapper extends BaseMapper<FeedbackTicket> {
}
