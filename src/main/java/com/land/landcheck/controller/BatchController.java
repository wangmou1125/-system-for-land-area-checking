package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.AreaCheckBatch;
import com.land.landcheck.entity.SysUser;
import com.land.landcheck.mapper.AreaCheckBatchMapper;
import com.land.landcheck.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 导入批次查询接口。仅管理员与核查员可查看 GeoJSON 导入记录、异常数量及导入人。
 */
@RestController
@RequestMapping("/api/batches")
@RequiredArgsConstructor
public class BatchController {
    private final AreaCheckBatchMapper batchMapper;
    private final SysUserMapper userMapper;

    @GetMapping
    @RequireRole({"ADMIN", "INSPECTOR"})
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize) {
        Page<AreaCheckBatch> page = batchMapper.selectPage(new Page<>(pageNum, pageSize),
                new LambdaQueryWrapper<AreaCheckBatch>().orderByDesc(AreaCheckBatch::getId));
        Map<Long, SysUser> users = new HashMap<>();
        Set<Long> ids = new java.util.HashSet<>();
        page.getRecords().forEach(b -> {
            if (b.getImporterId() != null) ids.add(b.getImporterId());
        });
        if (!ids.isEmpty()) userMapper.selectBatchIds(ids).forEach(u -> users.put(u.getId(), u));
        Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("batch", b);
            SysUser u = users.get(b.getImporterId());
            m.put("importerName", u == null ? "" : u.getRealName());
            return m;
        }).toList());
        return Result.ok(result);
    }
}
