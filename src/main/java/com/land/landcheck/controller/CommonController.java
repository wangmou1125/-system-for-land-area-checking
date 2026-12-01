package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.DictItem;
import com.land.landcheck.entity.DictType;
import com.land.landcheck.entity.Notice;
import com.land.landcheck.entity.SysConfig;
import com.land.landcheck.mapper.DictItemMapper;
import com.land.landcheck.mapper.DictTypeMapper;
import com.land.landcheck.mapper.NoticeMapper;
import com.land.landcheck.service.ConfigService;
import com.land.landcheck.service.PlotService;
import com.land.landcheck.service.RegionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 公共基础数据接口：区划树、村组、字典、地类、系统配置与公告，供各页面初始化下拉选项。
 */
@RestController
@RequestMapping("/api/common")
@RequiredArgsConstructor
public class CommonController {
    private final RegionService regionService;
    private final PlotService plotService;
    private final ConfigService configService;
    private final DictTypeMapper dictTypeMapper;
    private final DictItemMapper dictItemMapper;
    private final NoticeMapper noticeMapper;

    @GetMapping("/regions/tree")
    public Result<List<Map<String, Object>>> regionTree() {
        return Result.ok(regionService.tree());
    }

    @GetMapping("/villages")
    public Result<List<String>> villages() {
        return Result.ok(plotService.villages());
    }

    @GetMapping("/dicts/{code}")
    public Result<List<DictItem>> dict(@PathVariable String code) {
        DictType type = dictTypeMapper.selectOne(new LambdaQueryWrapper<DictType>().eq(DictType::getDictCode, code).last("limit 1"));
        if (type == null) return Result.ok(List.of());
        return Result.ok(dictItemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getDictTypeId, type.getId()).eq(DictItem::getStatus, 1).orderByAsc(DictItem::getSort)));
    }

    @GetMapping("/land-types")
    public Result<List<String>> landTypes() {
        DictType type = dictTypeMapper.selectOne(new LambdaQueryWrapper<DictType>().eq(DictType::getDictCode, "land_type").last("limit 1"));
        if (type == null) return Result.ok(List.of("旱地", "水浇地", "树地"));
        return Result.ok(dictItemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                        .eq(DictItem::getDictTypeId, type.getId()).eq(DictItem::getStatus, 1).orderByAsc(DictItem::getSort))
                .stream().map(DictItem::getItemValue).collect(Collectors.toList()));
    }

    @GetMapping("/configs")
    public Result<Map<String, String>> configs() {
        Map<String, String> map = configService.list().stream()
                .collect(Collectors.toMap(SysConfig::getConfigKey, c -> c.getConfigValue() == null ? "" : c.getConfigValue(), (a, b) -> a, LinkedHashMap::new));
        return Result.ok(map);
    }

    @GetMapping("/notices")
    public Result<List<Notice>> notices() {
        return Result.ok(noticeMapper.selectList(new LambdaQueryWrapper<Notice>()
                .eq(Notice::getStatus, 1).orderByDesc(Notice::getPublishTime).last("limit 5")));
    }
}
