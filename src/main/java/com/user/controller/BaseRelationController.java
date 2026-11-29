package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.user.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 关联表通用控制器：提供 列表查询 / 新增 / 批量新增 / 按条件删除 / 存在性检查。
 * 关联表为复合主键，删除必须带条件，避免误删全表。
 */
public abstract class BaseRelationController<T> {

    protected abstract IService<T> service();

    /** 允许的查询/删除键（数据库列名），同时用于自动构造条件与删除安全检查 */
    protected abstract List<String> filterKeys();

    protected QueryWrapper<T> buildWrapper(Map<String, Object> params) {
        QueryWrapper<T> w = new QueryWrapper<>();
        for (String key : filterKeys()) {
            Object v = params.get(key);
            if (v != null && !"".equals(v)) w.eq(key, v);
        }
        return w;
    }

    @GetMapping("/list")
    public Object list(@RequestParam Map<String, Object> params) {
        return Result.ok(service().list(buildWrapper(params)));
    }

    @GetMapping("/exists")
    public Object exists(@RequestParam Map<String, Object> params) {
        return Result.ok(service().count(buildWrapper(params)) > 0);
    }

    @PostMapping("/add")
    public Object add(@RequestBody T entity) {
        try {
            return service().save(entity) ? Result.ok("新增成功", entity) : Result.fail("新增失败（可能已存在）");
        } catch (Exception e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("Duplicate") || msg.contains("duplicate")) {
                return Result.fail("关联已存在");
            }
            return Result.fail("新增失败：" + msg);
        }
    }

    @PostMapping("/batch-add")
    public Object batchAdd(@RequestBody List<T> list) {
        if (list == null || list.isEmpty()) return Result.fail("列表为空");
        return service().saveBatch(list) ? Result.ok("批量新增成功", null) : Result.fail("批量新增失败");
    }

    @DeleteMapping("/delete")
    public Object delete(@RequestParam Map<String, Object> params) {
        boolean any = false;
        for (String key : filterKeys()) {
            Object v = params.get(key);
            if (v != null && !"".equals(v)) { any = true; break; }
        }
        if (!any) return Result.fail("删除必须至少带一个条件键：" + String.join(",", filterKeys()));
        return service().remove(buildWrapper(params)) ? Result.ok("删除成功", null) : Result.fail("删除失败");
    }
}
