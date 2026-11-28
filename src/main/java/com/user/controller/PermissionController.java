package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.SysPermission;
import com.user.mapper.SysPermissionMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Service
class SysPermissionService extends ServiceImpl<SysPermissionMapper, SysPermission> { }

@RestController
@RequestMapping("/api/permission")
public class PermissionController extends BaseCrudController<SysPermission, Long> {
    private final SysPermissionService service;
    public PermissionController(SysPermissionService service) { this.service = service; }
    @Override protected IService<SysPermission> service() { return service; }

    @Override
    protected QueryWrapper<SysPermission> queryWrapper(Map<String, Object> params) {
        QueryWrapper<SysPermission> w = new QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        return w;
    }
}
