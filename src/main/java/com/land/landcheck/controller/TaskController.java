package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.Result;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.entity.Inspector;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.VerifyTask;
import com.land.landcheck.mapper.InspectorMapper;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.mapper.VerifyTaskMapper;
import com.land.landcheck.service.VerifyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
@RequireRole({"ADMIN", "INSPECTOR"})
public class TaskController {
    private final VerifyService verifyService;
    private final VerifyTaskMapper taskMapper;
    private final PlotMapper plotMapper;
    private final InspectorMapper inspectorMapper;

    @GetMapping
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String keyword) {
        return Result.ok(verifyService.taskPage(pageNum, pageSize, status, keyword, null));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        VerifyTask task = taskMapper.selectById(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("task", task);
        if (task != null) {
            Plot p = plotMapper.selectById(task.getPlotId());
            m.put("plot", p);
            if (task.getInspectorId() != null) {
                Inspector i = inspectorMapper.selectById(task.getInspectorId());
                m.put("inspector", i);
            }
            m.put("logs", verifyService.taskLogs(id));
        }
        return Result.ok(m);
    }

    @PostMapping
    public Result<VerifyTask> create(@RequestBody VerifyTask task) {
        return Result.ok(verifyService.createTask(task));
    }

    @PutMapping("/{id}/status")
    public Result<Void> status(@PathVariable Long id, @RequestParam String status) {
        verifyService.updateTaskStatus(id, status);
        return Result.ok();
    }

    @GetMapping("/{id}/logs")
    public Result<List<Map<String, Object>>> logs(@PathVariable Long id) {
        return Result.ok(verifyService.taskLogs(id));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        taskMapper.deleteById(id);
        return Result.ok();
    }
}
