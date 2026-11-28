package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.*;
import com.user.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@Service
class SysRoleService extends ServiceImpl<SysRoleMapper, SysRole> { }

@RestController
@RequestMapping("/api/role")
public class RoleController extends BaseCrudController<SysRole, Long> {

    private final SysRoleService roleService;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysMenuMapper menuMapper;
    private final SysPermissionMapper permissionMapper;

    public RoleController(SysRoleService roleService, SysRoleMenuMapper roleMenuMapper,
                          SysRolePermissionMapper rolePermissionMapper, SysUserRoleMapper userRoleMapper,
                          SysMenuMapper menuMapper, SysPermissionMapper permissionMapper) {
        this.roleService = roleService;
        this.roleMenuMapper = roleMenuMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.menuMapper = menuMapper;
        this.permissionMapper = permissionMapper;
    }

    @Override protected IService<SysRole> service() { return roleService; }

    @Override
    protected com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysRole> queryWrapper(Map<String, Object> params) {
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysRole> w =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        return w;
    }

    /** 给角色分配菜单 */
    @PostMapping("/assign-menus")
    public Object assignMenus(@RequestBody Map<String, Object> body) {
        Long roleId = Long.valueOf(String.valueOf(body.get("roleId")));
        @SuppressWarnings("unchecked")
        List<Object> ids = (List<Object>) body.get("menuIds");
        roleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleId, roleId));
        if (ids != null) {
            for (Object id : ids) {
                SysRoleMenu rm = new SysRoleMenu();
                rm.setRoleId(roleId);
                rm.setMenuId(Long.valueOf(String.valueOf(id)));
                roleMenuMapper.insert(rm);
            }
        }
        return Result.ok("菜单分配成功", null);
    }

    /** 给角色分配权限 */
    @PostMapping("/assign-permissions")
    public Object assignPermissions(@RequestBody Map<String, Object> body) {
        Long roleId = Long.valueOf(String.valueOf(body.get("roleId")));
        @SuppressWarnings("unchecked")
        List<Object> ids = (List<Object>) body.get("permissionIds");
        rolePermissionMapper.delete(new LambdaQueryWrapper<SysRolePermission>()
                .eq(SysRolePermission::getRoleId, roleId));
        if (ids != null) {
            for (Object id : ids) {
                SysRolePermission rp = new SysRolePermission();
                rp.setRoleId(roleId);
                rp.setPermissionId(Long.valueOf(String.valueOf(id)));
                rolePermissionMapper.insert(rp);
            }
        }
        return Result.ok("权限分配成功", null);
    }

    /** 查询角色已分配的菜单和权限 */
    @GetMapping("/grants/{roleId}")
    public Object grants(@PathVariable Long roleId) {
        List<Long> menuIds = roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                        .eq(SysRoleMenu::getRoleId, roleId)).stream()
                .map(SysRoleMenu::getMenuId).collect(Collectors.toList());
        List<Long> permissionIds = rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                        .eq(SysRolePermission::getRoleId, roleId)).stream()
                .map(SysRolePermission::getPermissionId).collect(Collectors.toList());
        return Result.ok(Map.of("menuIds", menuIds, "permissionIds", permissionIds));
    }

    /** 给用户分配角色（先清空该用户原有角色） */
    @PostMapping("/assign-user")
    public Object assignUser(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(String.valueOf(body.get("userId")));
        @SuppressWarnings("unchecked")
        List<Object> roleIds = (List<Object>) body.get("roleIds");
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, userId));
        if (roleIds != null) {
            for (Object id : roleIds) {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(Long.valueOf(String.valueOf(id)));
                userRoleMapper.insert(ur);
            }
        }
        return Result.ok("用户角色分配成功", null);
    }
}
