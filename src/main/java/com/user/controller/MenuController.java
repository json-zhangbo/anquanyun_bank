package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.SysMenu;
import com.user.entity.SysTenantMenu;
import com.user.mapper.SysMenuMapper;
import com.user.mapper.SysTenantMenuMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@Service
class SysMenuService extends ServiceImpl<SysMenuMapper, SysMenu> { }

@RestController
@RequestMapping("/api/menu")
public class MenuController extends BaseCrudController<SysMenu, Long> {

    private final SysMenuService service;
    private final SysTenantMenuMapper tenantMenuMapper;

    public MenuController(SysMenuService service, SysTenantMenuMapper tenantMenuMapper) {
        this.service = service;
        this.tenantMenuMapper = tenantMenuMapper;
    }

    @Override protected IService<SysMenu> service() { return service; }

    @Override
    protected QueryWrapper<SysMenu> queryWrapper(Map<String, Object> params) {
        QueryWrapper<SysMenu> w = new QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        w.orderByAsc("sort");
        return w;
    }

    /** 当前租户可用菜单（含平台通用 tenant_id=''） */
    @GetMapping("/available")
    public Object available(@RequestParam String tenantId) {
        List<SysTenantMenu> grants = tenantMenuMapper.selectList(new QueryWrapper<SysTenantMenu>()
                .eq("tenant_id", tenantId));
        Set<Long> ids = grants.stream().map(SysTenantMenu::getMenuId).collect(Collectors.toSet());
        List<SysMenu> menus = service.list(new QueryWrapper<SysMenu>().orderByAsc("sort"));
        return Result.ok(menus.stream().filter(m -> ids.contains(m.getId()) || "".equals(m.getTenantId()))
                .collect(Collectors.toList()));
    }

    /** 配置租户可用菜单 */
    @PostMapping("/grant")
    public Object grant(@RequestBody Map<String, Object> body) {
        String tenantId = String.valueOf(body.get("tenantId"));
        @SuppressWarnings("unchecked")
        List<Object> menuIds = (List<Object>) body.get("menuIds");
        tenantMenuMapper.delete(new QueryWrapper<SysTenantMenu>().eq("tenant_id", tenantId));
        if (menuIds != null) {
            for (Object id : menuIds) {
                SysTenantMenu tm = new SysTenantMenu();
                tm.setTenantId(tenantId);
                tm.setMenuId(Long.valueOf(String.valueOf(id)));
                tenantMenuMapper.insert(tm);
            }
        }
        return Result.ok("租户菜单授权成功", null);
    }
}
