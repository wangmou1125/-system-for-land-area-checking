package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.BizException;
import com.land.landcheck.entity.SysConfig;
import com.land.landcheck.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 系统参数服务。
 *
 * <p>读取 sys_config 表的键值配置（面积差异容差、地图中心、系统名称等），
 * 提供带默认值的读取方法；管理员可在“系统配置”页面在线修改。</p>
 */
@Service
@RequiredArgsConstructor
public class ConfigService {
    private final SysConfigMapper configMapper;

    /**
     * 查询全部系统参数。
     */
    public List<SysConfig> list() {
        return configMapper.selectList(new LambdaQueryWrapper<SysConfig>().orderByAsc(SysConfig::getId));
    }

    /**
     * 按键读取配置值，不存在时返回默认值。
     */
    public String get(String key, String defaultValue) {
        SysConfig c = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key).last("limit 1"));
        return c == null || c.getConfigValue() == null ? defaultValue : c.getConfigValue();
    }

    /**
     * 面积差异容差（%），默认 3，用于异常地块判定。
     */
    public double threshold() {
        try {
            return Double.parseDouble(get("area_diff_threshold", "3"));
        } catch (Exception e) {
            return 3;
        }
    }

    /**
     * 更新配置项。
     */
    public void update(SysConfig config) {
        if (config.getId() == null) throw new BizException("配置不存在");
        configMapper.updateById(config);
    }
}
