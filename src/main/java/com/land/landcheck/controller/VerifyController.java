package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.dto.VerifyReq;
import com.land.landcheck.entity.VerifyRecord;
import com.land.landcheck.service.VerifyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 核查记录接口。
 *
 * <p>查询对所有登录用户开放，提交核查结果仅管理员与核查员可用；
 * 提交后会同步更新地块面积状态并办结关联任务。</p>
 */
@RestController
@RequestMapping("/api/verify-records")
@RequiredArgsConstructor
public class VerifyController {

    private final VerifyService verifyService;

    /**
     * 分页查询核查记录。
     *
     * @param keyword  地块编号或权属人
     * @param abnormal 是否异常：1 异常，0 正常，不传为全部
     * @param plotId   指定地块
     */
    @GetMapping
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Integer abnormal,
                                                  @RequestParam(required = false) Long plotId) {
        return Result.ok(verifyService.recordPage(pageNum, pageSize, keyword, abnormal, plotId));
    }

    /**
     * 提交核查结果。
     */
    @PostMapping
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<VerifyRecord> create(@Valid @RequestBody VerifyReq req) {
        return Result.ok(verifyService.createRecord(req));
    }
}
