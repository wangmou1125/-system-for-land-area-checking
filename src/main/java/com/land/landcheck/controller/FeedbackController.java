package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.dto.FeedbackReq;
import com.land.landcheck.dto.HandleReq;
import com.land.landcheck.entity.FeedbackReply;
import com.land.landcheck.entity.FeedbackTicket;
import com.land.landcheck.service.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 异议工单接口：农户提交与查看，核查员/管理员回复与办结。
 */
@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {
    private final FeedbackService feedbackService;

    @GetMapping
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String keyword) {
        return Result.ok(feedbackService.page(pageNum, pageSize, status, keyword));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(feedbackService.detail(id));
    }

    @PostMapping
    @RequireRole("FARMER")
    public Result<FeedbackTicket> create(@Valid @RequestBody FeedbackReq req) {
        return Result.ok(feedbackService.create(req));
    }

    @PostMapping("/{id}/reply")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<FeedbackReply> reply(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.ok(feedbackService.reply(id, body.get("content")));
    }

    @PutMapping("/{id}/handle")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Void> handle(@PathVariable Long id, @Valid @RequestBody HandleReq req) {
        feedbackService.handle(id, req);
        return Result.ok();
    }
}
