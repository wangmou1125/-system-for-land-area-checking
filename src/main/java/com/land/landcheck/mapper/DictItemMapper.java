package com.land.landcheck.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.land.landcheck.entity.DictItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 字典项表 Mapper。
 *
 * <p>继承 MyBatis-Plus BaseMapper 提供的通用 CRUD 能力。</p>
 */
@Mapper
public interface DictItemMapper extends BaseMapper<DictItem> {
}
