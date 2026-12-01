package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.Result;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.dto.VerifyReq;
import com.land.landcheck.entity.VerifyRecord;
import com.land.landcheck.service.VerifyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/verify-records")
@RequiredArgsConstructor
public class VerifyController {
    private final VerifyService verifyService;

    @GetMapping
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Integer abnormal,
                                                  @RequestParam(required = false) Long plotId) {
        return Result.ok(verifyService.recordPage(pageNum, pageSize, keyword, abnormal, plotId));
    }

    @PostMapping
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<VerifyRecord> create(@RequestBody VerifyReq req) {
        return Result.ok(verifyService.createRecord(req));
    }
}
