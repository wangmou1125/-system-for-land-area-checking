package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 系统用户表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
