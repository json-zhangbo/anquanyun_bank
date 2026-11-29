package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.SysMenu;
import com.user.entity.SysRoleMenu;
import com.user.mapper.SysMenuMapper;
import com.user.mapper.SysRoleMenuMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Service
class SysRoleMenuService extends ServiceImpl<SysRoleMenuMapper, SysRoleMenu> { }

/** 角色-菜单关联：/api/role-menu */
@RestController
@RequestMapping("/api/role-menu")
public class RoleMenuController extends BaseRelationController<SysRoleMenu> {

    private final SysRoleMenuService service;
    private final SysMenuMapper menuMapper;

    public RoleMenuController(SysRoleMenuService service, SysMenuMapper menuMapper) {
        this.service = service;
        this.menuMapper = menuMapper;
    }

    @Override protected IService<SysRoleMenu> service() { return service; }
    @Override protected List<String> filterKeys() { return List.of("role_id", "menu_id"); }

    /** 查询某角色已分配的菜单（含菜单详情） */
    @GetMapping("/menus-of-role")
    public Object menusOfRole(@RequestParam Long roleId) {
        List<Long> menuIds = service.list(new QueryWrapper<SysRoleMenu>().eq("role_id", roleId))
                .stream().map(SysRoleMenu::getMenuId).collect(Collectors.toList());
        if (menuIds.isEmpty()) return Result.ok(List.of());
        return Result.ok(menuMapper.selectBatchIds(menuIds));
    }

    /** 覆盖式设置角色菜单 */
    @PostMapping("/assign")
    public Object assign(@RequestParam Long roleId, @RequestBody List<Long> menuIds) {
        service.remove(new QueryWrapper<SysRoleMenu>().eq("role_id", roleId));
        if (menuIds != null) {
            for (Long menuId : menuIds) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(roleId);
                rm.setMenuId(menuId);
                service.save(rm);
            }
        }
        return Result.ok("菜单分配成功", null);
    }
}
