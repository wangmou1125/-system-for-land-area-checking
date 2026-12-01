package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.PlotChange;
import com.land.landcheck.entity.SysUser;
import com.land.landcheck.mapper.PlotChangeMapper;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

/**
 * 地块变更留痕查询接口，记录面积、权属、几何等变更前后的快照与操作人。
 */
@RestController
@RequestMapping("/api/changes")
@RequiredArgsConstructor
@RequireRole({"ADMIN", "INSPECTOR"})
public class ChangeController {
    private final PlotChangeMapper changeMapper;
    private final PlotMapper plotMapper;
    private final SysUserMapper userMapper;

    @GetMapping
    public Result<Page<Map<String, Object>>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String changeType,
                                                  @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<PlotChange> q = new LambdaQueryWrapper<>();
        if (changeType != null && !changeType.isBlank()) q.eq(PlotChange::getChangeType, changeType);
        if (keyword != null && !keyword.isBlank()) {
            List<Long> ids = plotMapper.selectList(new LambdaQueryWrapper<Plot>()
                            .like(Plot::getPlotCode, keyword).or().like(Plot::getOwnerName, keyword))
                    .stream().map(Plot::getId).toList();
            if (ids.isEmpty()) return Result.ok(new Page<>(pageNum, pageSize, 0));
            q.in(PlotChange::getPlotId, ids);
        }
        q.orderByDesc(PlotChange::getId);
        Page<PlotChange> page = changeMapper.selectPage(new Page<>(pageNum, pageSize), q);
        Map<Long, Plot> plots = new HashMap<>();
        Map<Long, SysUser> users = new HashMap<>();
        if (!page.getRecords().isEmpty()) {
            Set<Long> pids = new HashSet<>(), uids = new HashSet<>();
            page.getRecords().forEach(c -> {
                pids.add(c.getPlotId());
                if (c.getOperatorId() != null) uids.add(c.getOperatorId());
            });
            plotMapper.selectBatchIds(pids).forEach(p -> plots.put(p.getId(), p));
            if (!uids.isEmpty()) userMapper.selectBatchIds(uids).forEach(u -> users.put(u.getId(), u));
        }
        Page<Map<String, Object>> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("change", c);
            Plot p = plots.get(c.getPlotId());
            m.put("plotCode", p == null ? "" : p.getPlotCode());
            m.put("ownerName", p == null ? "" : p.getOwnerName());
            m.put("villageGroup", p == null ? "" : p.getVillageGroup());
            SysUser u = users.get(c.getOperatorId());
            m.put("operatorName", u == null ? "" : u.getRealName());
            return m;
        }).toList());
        return Result.ok(result);
    }
}
