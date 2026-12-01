package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.BizException;
import com.land.landcheck.entity.SysConfig;
import com.land.landcheck.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConfigService {
    private final SysConfigMapper configMapper;

    public List<SysConfig> list() {
        return configMapper.selectList(new LambdaQueryWrapper<SysConfig>().orderByAsc(SysConfig::getId));
    }

    public String get(String key, String defaultValue) {
        SysConfig c = configMapper.selectOne(new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key).last("limit 1"));
        return c == null || c.getConfigValue() == null ? defaultValue : c.getConfigValue();
    }

    public double threshold() {
        try {
            return Double.parseDouble(get("area_diff_threshold", "3"));
        } catch (Exception e) {
            return 3;
        }
    }

    public void update(SysConfig config) {
        if (config.getId() == null) throw new BizException("配置不存在");
        configMapper.updateById(config);
    }
}
