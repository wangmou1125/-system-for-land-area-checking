package com.land.landcheck.controller;

import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.service.ExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 核查台账与村级报告导出接口，仅管理员与核查员可用。
 */
@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
@RequireRole({"ADMIN", "INSPECTOR"})
public class ExportController {

    private final ExportService exportService;

    /**
     * 核查台账数据（前端生成 Excel）。
     */
    @GetMapping("/ledger")
    public Result<Map<String, Object>> ledger(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) Integer abnormal,
                                              @RequestParam(required = false) String village) {
        return Result.ok(exportService.ledger(keyword, abnormal, village));
    }

    /**
     * 村级核查报告统计数据（前端打印为 PDF）。
     */
    @GetMapping("/village-report")
    public Result<Map<String, Object>> villageReport(@RequestParam(required = false) String village) {
        return Result.ok(exportService.villageReport(village));
    }
}
