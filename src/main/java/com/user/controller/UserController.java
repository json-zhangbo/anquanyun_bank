package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.SysUser;
import com.user.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Service
class SysUserService extends ServiceImpl<SysUserMapper, SysUser> { }

@RestController
@RequestMapping("/api/user")
public class UserController extends BaseCrudController<SysUser, Long> {
    private final SysUserService service;
    public UserController(SysUserService service) { this.service = service; }
    @Override protected IService<SysUser> service() { return service; }

    @Override
    protected QueryWrapper<SysUser> queryWrapper(Map<String, Object> params) {
        QueryWrapper<SysUser> w = new QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        if (params.get("name") != null && !"".equals(params.get("name"))) {
            w.like("name", params.get("name"));
        }
        return w;
    }
}
