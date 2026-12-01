package com.land.landcheck.controller;

import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.SysConfig;
import com.land.landcheck.service.ConfigService;
import com.land.landcheck.service.LogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统参数管理接口，仅管理员可修改。
 */
@RestController
@RequestMapping("/api/configs")
@RequiredArgsConstructor
@RequireRole("ADMIN")
public class ConfigController {
    private final ConfigService configService;
    private final LogService logService;

    @GetMapping
    public Result<List<SysConfig>> list() {
        return Result.ok(configService.list());
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody SysConfig config) {
        config.setId(id);
        configService.update(config);
        logService.record("系统配置", "修改配置 " + config.getConfigName(), "PUT", config.getConfigValue());
        return Result.ok();
    }
}
