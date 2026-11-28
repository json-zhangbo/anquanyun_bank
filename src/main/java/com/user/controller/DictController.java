package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.SysDictItem;
import com.user.entity.SysDictType;
import com.user.mapper.SysDictItemMapper;
import com.user.mapper.SysDictTypeMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
class SysDictTypeService extends ServiceImpl<SysDictTypeMapper, SysDictType> { }
@Service
class SysDictItemService extends ServiceImpl<SysDictItemMapper, SysDictItem> { }

/** 数据字典：类型与明细统一管理 */
@RestController
@RequestMapping("/api/dict")
public class DictController {

    private final SysDictTypeService typeService;
    private final SysDictItemService itemService;

    public DictController(SysDictTypeService typeService, SysDictItemService itemService) {
        this.typeService = typeService;
        this.itemService = itemService;
    }

    @GetMapping("/types")
    public Object types(@RequestParam(required = false) String tenantId) {
        QueryWrapper<SysDictType> w = new QueryWrapper<>();
        if (tenantId != null && !"".equals(tenantId)) w.eq("tenant_id", tenantId);
        return Result.ok(typeService.list(w));
    }

    @GetMapping("/items")
    public Object items(@RequestParam(required = false) String tenantId,
                        @RequestParam(required = false) String dictCode) {
        QueryWrapper<SysDictItem> w = new QueryWrapper<>();
        if (tenantId != null && !"".equals(tenantId)) w.eq("tenant_id", tenantId);
        if (dictCode != null && !"".equals(dictCode)) w.eq("dict_code", dictCode);
        w.orderByAsc("sort");
        return Result.ok(itemService.list(w));
    }

    /** 按租户一次性取所有字典：{ area: [...], device_type: [...], post: [...] } */
    @GetMapping("/all")
    public Object all(@RequestParam String tenantId) {
        Map<String, List<SysDictItem>> grouped = new LinkedHashMap<>();
        for (SysDictItem it : itemService.list(new QueryWrapper<SysDictItem>()
                .eq("tenant_id", tenantId).orderByAsc("sort"))) {
            grouped.computeIfAbsent(it.getDictCode(), k -> new java.util.ArrayList<>()).add(it);
        }
        return Result.ok(grouped);
    }

    @PostMapping("/type")
    public Object saveType(@RequestBody SysDictType type) {
        return typeService.saveOrUpdate(type) ? Result.ok("保存成功", type) : Result.fail("保存失败");
    }

    @PostMapping("/item")
    public Object saveItem(@RequestBody SysDictItem item) {
        return itemService.saveOrUpdate(item) ? Result.ok("保存成功", item) : Result.fail("保存失败");
    }

    @DeleteMapping("/item/{id}")
    public Object deleteItem(@PathVariable Long id) {
        return itemService.removeById(id) ? Result.ok("删除成功", null) : Result.fail("删除失败");
    }
}
