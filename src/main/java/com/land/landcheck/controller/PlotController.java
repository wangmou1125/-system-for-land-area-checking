package com.land.landcheck.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.Result;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.dto.PlotSaveReq;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.PlotAttachment;
import com.land.landcheck.service.OverlapService;
import com.land.landcheck.service.PlotService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/plots")
@RequiredArgsConstructor
public class PlotController {
    private final PlotService plotService;
    private final OverlapService overlapService;

    @GetMapping
    public Result<Page<Plot>> page(@RequestParam(defaultValue = "1") int pageNum,
                                   @RequestParam(defaultValue = "10") int pageSize,
                                   @RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) String village,
                                   @RequestParam(required = false) String landType,
                                   @RequestParam(required = false) String areaStatus) {
        return Result.ok(plotService.page(pageNum, pageSize, keyword, village, landType, areaStatus));
    }

    @GetMapping("/map")
    public Result<List<Map<String, Object>>> map() {
        return Result.ok(plotService.mapData());
    }

    @GetMapping("/villages")
    public Result<List<String>> villages() {
        return Result.ok(plotService.villages());
    }

    @GetMapping("/overlaps")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Map<String, Object>>> overlaps() {
        return Result.ok(overlapService.detect());
    }

    @PostMapping("/detect-overlaps")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<List<Map<String, Object>>> detectOverlaps() {
        return Result.ok(overlapService.detect());
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(plotService.detail(id));
    }

    @PostMapping
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Plot> save(@RequestBody PlotSaveReq req) {
        return Result.ok(plotService.save(req));
    }

    @PutMapping("/{id}")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Plot> update(@PathVariable Long id, @RequestBody PlotSaveReq req) {
        req.setId(id);
        return Result.ok(plotService.save(req));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        plotService.delete(id);
        return Result.ok();
    }

    @PostMapping("/import")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Map<String, Object>> importGeoJson(@RequestParam("file") MultipartFile file) {
        return Result.ok(plotService.importGeoJson(file));
    }

    @PostMapping("/{id}/recalc")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Void> recalc(@PathVariable Long id) {
        plotService.recalc(id);
        return Result.ok();
    }

    @GetMapping("/{id}/attachments")
    public Result<List<PlotAttachment>> attachments(@PathVariable Long id) {
        return Result.ok(plotService.attachments(id));
    }

    @PostMapping("/{id}/attachments")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<PlotAttachment> uploadAttachment(@PathVariable Long id,
                                                   @RequestParam("file") MultipartFile file,
                                                   @RequestParam(required = false) String type,
                                                   @RequestParam(required = false) String remark) {
        return Result.ok(plotService.addAttachment(id, file, type, remark));
    }

    @DeleteMapping("/attachments/{id}")
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Void> deleteAttachment(@PathVariable Long id) {
        plotService.deleteAttachment(id);
        return Result.ok();
    }
}
