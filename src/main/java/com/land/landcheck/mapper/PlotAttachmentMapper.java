package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.PlotAttachment;
import org.apache.ibatis.annotations.Mapper;

/**
 * 地块附件表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface PlotAttachmentMapper extends BaseMapper<PlotAttachment> {
}
