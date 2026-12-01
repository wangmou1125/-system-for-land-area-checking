package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.AuthContext;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.Notice;
import com.land.landcheck.mapper.NoticeMapper;
import com.land.landcheck.service.LogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 通知公告管理接口：查询、编辑、删除，写操作仅管理员可用。
 */
@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class NoticeController {
    private final NoticeMapper noticeMapper;
    private final LogService logService;

    @GetMapping
    public Result<List<Notice>> list(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Notice> q = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) q.like(Notice::getTitle, keyword);
        q.orderByDesc(Notice::getId);
        return Result.ok(noticeMapper.selectList(q));
    }

    @GetMapping("/page")
    @RequireRole("ADMIN")
    public Result<Page<Notice>> page(@RequestParam(defaultValue = "1") int pageNum,
                                     @RequestParam(defaultValue = "10") int pageSize,
                                     @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Notice> q = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) q.like(Notice::getTitle, keyword);
        q.orderByDesc(Notice::getId);
        return Result.ok(noticeMapper.selectPage(new Page<>(pageNum, pageSize), q));
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<Notice> create(@RequestBody Notice notice) {
        notice.setId(null);
        notice.setPublisherId(AuthContext.userId());
        if (notice.getPublishTime() == null) notice.setPublishTime(LocalDateTime.now());
        if (notice.getStatus() == null) notice.setStatus(1);
        noticeMapper.insert(notice);
        logService.record("通知公告", "发布公告 " + notice.getTitle(), "POST", null);
        return Result.ok(notice);
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> update(@PathVariable Long id, @RequestBody Notice notice) {
        notice.setId(id);
        noticeMapper.updateById(notice);
        logService.record("通知公告", "编辑公告 " + notice.getTitle(), "PUT", null);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        noticeMapper.deleteById(id);
        logService.record("通知公告", "删除公告 id=" + id, "DELETE", null);
        return Result.ok();
    }
}
