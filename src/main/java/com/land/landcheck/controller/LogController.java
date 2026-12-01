package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.SysLog;
import com.land.landcheck.mapper.SysLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志查询接口，仅管理员可访问。
 */
@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
@RequireRole("ADMIN")
public class LogController {
    private final SysLogMapper logMapper;

    @GetMapping
    public Result<Page<SysLog>> page(@RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "10") int pageSize,
                                     @RequestParam(required = false) String keyword,
                                     @RequestParam(required = false) String module) {
        LambdaQueryWrapper<SysLog> q = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            q.and(w -> w.like(SysLog::getAction, keyword).or().like(SysLog::getUsername, keyword));
        }
        if (module != null && !module.isBlank()) q.eq(SysLog::getModule, module);
        q.orderByDesc(SysLog::getId);
        return Result.ok(logMapper.selectPage(new Page<>(pageNum, pageSize), q));
    }
}
