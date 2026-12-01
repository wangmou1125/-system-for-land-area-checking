package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 工作台统计接口，返回当前用户可见的数据概览。
 */
@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    @GetMapping
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(dashboardService.dashboard());
    }
}
