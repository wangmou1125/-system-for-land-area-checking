package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.SysConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统参数表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface SysConfigMapper extends BaseMapper<SysConfig> {
}
