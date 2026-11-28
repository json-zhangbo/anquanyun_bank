package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.SysPost;
import com.user.mapper.SysPostMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Service
class SysPostService extends ServiceImpl<SysPostMapper, SysPost> { }

@RestController
@RequestMapping("/api/post")
public class PostController extends BaseCrudController<SysPost, Long> {
    private final SysPostService service;
    public PostController(SysPostService service) { this.service = service; }
    @Override protected IService<SysPost> service() { return service; }

    @Override
    protected QueryWrapper<SysPost> queryWrapper(Map<String, Object> params) {
        QueryWrapper<SysPost> w = new QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        return w;
    }
}
