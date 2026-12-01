package com.land.landcheck.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.land.landcheck.common.RequireRole;
import com.land.landcheck.common.Result;
import com.land.landcheck.entity.DictItem;
import com.land.landcheck.entity.DictType;
import com.land.landcheck.mapper.DictItemMapper;
import com.land.landcheck.mapper.DictTypeMapper;
import com.land.landcheck.service.LogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 数据字典接口：字典类型与字典项的维护，写操作仅管理员可用。
 */
@RestController
@RequestMapping("/api/dicts")
@RequiredArgsConstructor
public class DictController {
    private final DictTypeMapper typeMapper;
    private final DictItemMapper itemMapper;
    private final LogService logService;

    @GetMapping("/types")
    public Result<List<DictType>> types() {
        return Result.ok(typeMapper.selectList(new LambdaQueryWrapper<DictType>().orderByAsc(DictType::getId)));
    }

    @PostMapping("/types")
    @RequireRole("ADMIN")
    public Result<DictType> addType(@RequestBody DictType type) {
        type.setId(null);
        typeMapper.insert(type);
        logService.record("数据字典", "新增字典类型 " + type.getDictName(), "POST", null);
        return Result.ok(type);
    }

    @PutMapping("/types/{id}")
    @RequireRole("ADMIN")
    public Result<Void> updateType(@PathVariable Long id, @RequestBody DictType type) {
        type.setId(id);
        typeMapper.updateById(type);
        return Result.ok();
    }

    @DeleteMapping("/types/{id}")
    @RequireRole("ADMIN")
    public Result<Void> deleteType(@PathVariable Long id) {
        if (itemMapper.selectCount(new LambdaQueryWrapper<DictItem>().eq(DictItem::getDictTypeId, id)) > 0)
            return Result.error(400, "请先删除该类型下的字典项");
        typeMapper.deleteById(id);
        return Result.ok();
    }

    @GetMapping("/items")
    public Result<List<DictItem>> items(@RequestParam Long typeId) {
        return Result.ok(itemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getDictTypeId, typeId).orderByAsc(DictItem::getSort)));
    }

    @PostMapping("/items")
    @RequireRole("ADMIN")
    public Result<DictItem> addItem(@RequestBody DictItem item) {
        item.setId(null);
        itemMapper.insert(item);
        return Result.ok(item);
    }

    @PutMapping("/items/{id}")
    @RequireRole("ADMIN")
    public Result<Void> updateItem(@PathVariable Long id, @RequestBody DictItem item) {
        item.setId(id);
        itemMapper.updateById(item);
        return Result.ok();
    }

    @DeleteMapping("/items/{id}")
    @RequireRole("ADMIN")
    public Result<Void> deleteItem(@PathVariable Long id) {
        itemMapper.deleteById(id);
        return Result.ok();
    }
}
