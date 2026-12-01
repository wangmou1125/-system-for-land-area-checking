package com.land.landcheck.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.BizException;
import com.land.landcheck.entity.Plot;
import com.land.landcheck.entity.Region;
import com.land.landcheck.mapper.PlotMapper;
import com.land.landcheck.mapper.RegionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 行政区划服务。
 *
 * <p>维护省/市/县/镇/村五级区划，提供树形结构、平铺列表与村级列表；
 * 删除前会校验是否存在下级区划或关联地块。</p>
 */
@Service
@RequiredArgsConstructor
public class RegionService {
    private final RegionMapper regionMapper;
    private final PlotMapper plotMapper;
    private final LogService logService;

    /**
     * 构建区划树，按 sort、id 排序。
     */
    public List<Map<String, Object>> tree() {
        List<Region> all = regionMapper.selectList(new LambdaQueryWrapper<Region>().orderByAsc(Region::getSort).orderByAsc(Region::getId));
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (Region r : all) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", r.getId());
            node.put("parentId", r.getParentId());
            node.put("label", r.getRegionName());
            node.put("regionName", r.getRegionName());
            node.put("regionCode", r.getRegionCode());
            node.put("level", r.getLevel());
            node.put("sort", r.getSort());
            node.put("status", r.getStatus());
            node.put("children", new ArrayList<Map<String, Object>>());
            nodes.put(r.getId(), node);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Region r : all) {
            Map<String, Object> node = nodes.get(r.getId());
            Map<String, Object> parent = nodes.get(r.getParentId());
            if (parent == null) roots.add(node);
            else ((List<Map<String, Object>>) parent.get("children")).add(node);
        }
        return roots;
    }

    public List<Region> flat() {
        return regionMapper.selectList(new LambdaQueryWrapper<Region>().orderByAsc(Region::getLevel).orderByAsc(Region::getSort));
    }

    /**
     * 新增或修改区划；未指定层级时按父级自动加一。
     */
    public Region save(Region region) {
        if (region.getRegionName() == null || region.getRegionName().isBlank()) throw new BizException("请填写区划名称");
        if (region.getParentId() == null) region.setParentId(0L);
        if (region.getLevel() == null) {
            Region parent = region.getParentId() == 0 ? null : regionMapper.selectById(region.getParentId());
            region.setLevel(parent == null ? 1 : parent.getLevel() + 1);
        }
        if (region.getId() == null) {
            regionMapper.insert(region);
        } else {
            Region old = regionMapper.selectById(region.getId());
            if (old == null) throw new BizException("区划不存在");
            if (region.getId().equals(region.getParentId())) throw new BizException("上级区划不能是自身");
            regionMapper.updateById(region);
        }
        logService.record("行政区划", "保存区划 " + region.getRegionName(), "POST", null);
        return region;
    }

    /**
     * 删除区划：存在下级或关联地块时拒绝删除。
     */
    public void delete(Long id) {
        if (regionMapper.selectCount(new LambdaQueryWrapper<Region>().eq(Region::getParentId, id)) > 0)
            throw new BizException("存在下级区划，不能删除");
        if (plotMapper.selectCount(new LambdaQueryWrapper<Plot>().eq(Plot::getRegionId, id).eq(Plot::getIsDeleted, 0)) > 0)
            throw new BizException("该区划下存在地块，不能删除");
        regionMapper.deleteById(id);
        logService.record("行政区划", "删除区划 id=" + id, "DELETE", null);
    }

    public List<Region> villages() {
        return regionMapper.selectList(new LambdaQueryWrapper<Region>().eq(Region::getLevel, 5).orderByAsc(Region::getSort));
    }

    public Map<Long, String> villageNames() {
        return regionMapper.selectList(new LambdaQueryWrapper<Region>().eq(Region::getLevel, 5))
                .stream().collect(Collectors.toMap(Region::getId, Region::getRegionName));
    }
}
