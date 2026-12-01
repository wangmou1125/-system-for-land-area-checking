package com.land.landcheck.controller;

import com.land.landcheck.common.Result;
import com.land.landcheck.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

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
