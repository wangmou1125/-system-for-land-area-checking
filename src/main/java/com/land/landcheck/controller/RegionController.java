package com.land.landcheck.controller;

import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.Region;
import com.land.landcheck.service.RegionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 行政区划管理接口，写操作仅管理员可用。
 */
@RestController
@RequestMapping("/api/regions")
@RequiredArgsConstructor
public class RegionController {
    private final RegionService regionService;

    @GetMapping
    public Result<List<Map<String, Object>>> tree() {
        return Result.ok(regionService.tree());
    }

    @GetMapping("/flat")
    public Result<List<Region>> flat() {
        return Result.ok(regionService.flat());
    }

    @GetMapping("/villages")
    public Result<List<Region>> villages() {
        return Result.ok(regionService.villages());
    }

    @PostMapping
    @RequireRole("ADMIN")
    public Result<Region> save(@RequestBody Region region) {
        return Result.ok(regionService.save(region));
    }

    @PutMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Region> update(@PathVariable Long id, @RequestBody Region region) {
        region.setId(id);
        return Result.ok(regionService.save(region));
    }

    @DeleteMapping("/{id}")
    @RequireRole("ADMIN")
    public Result<Void> delete(@PathVariable Long id) {
        regionService.delete(id);
        return Result.ok();
    }
}
