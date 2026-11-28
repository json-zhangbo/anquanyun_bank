package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.user.common.Result;
import org.springframework.web.bind.annotation.*;

import java.io.Serializable;
import java.util.Map;

/** 通用 CRUD 控制器：各管理接口继承即可得到分页列表 / 新增 / 修改 / 删除 / 单条查询 */
public abstract class BaseCrudController<T, ID extends Serializable> {

    protected abstract IService<T> service();

    /** 附加查询条件，子类可覆写 */
    protected QueryWrapper<T> queryWrapper(Map<String, Object> params) {
        return new QueryWrapper<>();
    }

    @GetMapping("/list")
    public Object list(@RequestParam(required = false) Integer page,
                       @RequestParam(required = false) Integer size,
                       @RequestParam Map<String, Object> params) {
        QueryWrapper<T> w = queryWrapper(params);
        params.remove("page");
        params.remove("size");
        if (page != null && size != null) {
            IPage<T> p = service().page(new Page<>(page, size), w);
            return Result.ok(Map.of("records", p.getRecords(), "total", p.getTotal()));
        }
        return Result.ok(service().list(w));
    }

    @GetMapping("/{id}")
    public Object get(@PathVariable ID id) {
        T entity = service().getById(id);
        return entity == null ? Result.fail("记录不存在") : Result.ok(entity);
    }

    @PostMapping
    public Object add(@RequestBody T entity) {
        return service().save(entity) ? Result.ok("新增成功", entity) : Result.fail("新增失败");
    }

    @PutMapping
    public Object update(@RequestBody T entity) {
        return service().updateById(entity) ? Result.ok("修改成功", entity) : Result.fail("修改失败");
    }

    @DeleteMapping("/{id}")
    public Object delete(@PathVariable ID id) {
        return service().removeById(id) ? Result.ok("删除成功", null) : Result.fail("删除失败");
    }
}
