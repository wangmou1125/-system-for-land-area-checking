package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.VerifyTaskLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 任务流转日志表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface VerifyTaskLogMapper extends BaseMapper<VerifyTaskLog> {
}
