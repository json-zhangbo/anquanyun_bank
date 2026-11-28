package com.user.controller;

import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.SysTenant;
import com.user.mapper.SysTenantMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Service
class SysTenantService extends ServiceImpl<SysTenantMapper, SysTenant> { }

@RestController
@RequestMapping("/api/tenant")
public class TenantController extends BaseCrudController<SysTenant, String> {
    private final SysTenantService service;
    public TenantController(SysTenantService service) { this.service = service; }
    @Override protected IService<SysTenant> service() { return service; }
}
