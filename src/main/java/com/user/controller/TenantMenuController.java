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

import java.util.List;
import java.util.stream.Collectors;

@Service
class SysTenantMenuService extends ServiceImpl<SysTenantMenuMapper, SysTenantMenu> { }

/** 租户-菜单授权关联：/api/tenant-menu */
@RestController
@RequestMapping("/api/tenant-menu")
public class TenantMenuController extends BaseRelationController<SysTenantMenu> {

    private final SysTenantMenuService service;
    private final SysMenuMapper menuMapper;

    public TenantMenuController(SysTenantMenuService service, SysMenuMapper menuMapper) {
        this.service = service;
        this.menuMapper = menuMapper;
    }

    @Override protected IService<SysTenantMenu> service() { return service; }
    @Override protected List<String> filterKeys() { return List.of("tenant_id", "menu_id"); }

    /** 查询某租户已授权的菜单（含菜单详情） */
    @GetMapping("/menus-of-tenant")
    public Object menusOfTenant(@RequestParam String tenantId) {
        List<Long> menuIds = service.list(new QueryWrapper<SysTenantMenu>().eq("tenant_id", tenantId))
                .stream().map(SysTenantMenu::getMenuId).collect(Collectors.toList());
        if (menuIds.isEmpty()) return Result.ok(List.of());
        return Result.ok(menuMapper.selectBatchIds(menuIds));
    }

    /** 覆盖式设置租户菜单授权 */
    @PostMapping("/assign")
    public Object assign(@RequestParam String tenantId, @RequestBody List<Long> menuIds) {
        service.remove(new QueryWrapper<SysTenantMenu>().eq("tenant_id", tenantId));
        if (menuIds != null) {
            for (Long menuId : menuIds) {
                SysTenantMenu tm = new SysTenantMenu();
                tm.setTenantId(tenantId);
                tm.setMenuId(menuId);
                service.save(tm);
            }
        }
        return Result.ok("租户菜单授权成功", null);
    }
}
