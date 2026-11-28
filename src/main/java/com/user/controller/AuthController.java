package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.user.common.Result;
import com.user.entity.*;
import com.user.mapper.*;
import com.user.service.SysAccountService;
import com.user.util.PasswordUtil;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final SysAccountService accountService;
    private final SysTenantMapper tenantMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMenuMapper roleMenuMapper;
    private final SysRolePermissionMapper rolePermissionMapper;

    public AuthController(SysAccountService accountService, SysTenantMapper tenantMapper,
                          SysUserMapper userMapper, SysRoleMapper roleMapper, SysMenuMapper menuMapper,
                          SysPermissionMapper permissionMapper, SysUserRoleMapper userRoleMapper,
                          SysRoleMenuMapper roleMenuMapper, SysRolePermissionMapper rolePermissionMapper) {
        this.accountService = accountService;
        this.tenantMapper = tenantMapper;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.menuMapper = menuMapper;
        this.permissionMapper = permissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    /** 登录：tenant + username + password */
    @PostMapping("/login")
    public Object login(@RequestBody Map<String, String> body) {
        String tenant = body.get("tenant");
        String username = body.get("username");
        String password = body.get("password");
        if (tenant == null || username == null || password == null) {
            return Result.fail("tenant / username / password 必填");
        }
        SysAccount acc = accountService.login(tenant, username, password);
        if (acc == null) return Result.fail("账号或密码错误，或账号已停用");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("tenantId", acc.getTenantId());
        data.put("username", acc.getUsername());
        SysTenant t = tenantMapper.selectById(acc.getTenantId());
        data.put("tenantName", t == null ? "" : t.getName());
        if (acc.getUserId() != null) {
            SysUser u = userMapper.selectById(acc.getUserId());
            data.put("realName", u == null ? "" : u.getName());
        }

        List<SysRole> roles = new ArrayList<>();
        List<SysMenu> menus = new ArrayList<>();
        List<SysPermission> perms = new ArrayList<>();
        if (acc.getUserId() != null) {
            List<SysUserRole> urs = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getUserId, acc.getUserId()));
            for (SysUserRole ur : urs) {
                SysRole role = roleMapper.selectById(ur.getRoleId());
                if (role == null || (role.getStatus() != null && role.getStatus() != 1)) continue;
                roles.add(role);
                roleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                                .eq(SysRoleMenu::getRoleId, role.getId()))
                        .forEach(rm -> {
                            SysMenu m = menuMapper.selectById(rm.getMenuId());
                            if (m != null) menus.add(m);
                        });
                rolePermissionMapper.selectList(new LambdaQueryWrapper<SysRolePermission>()
                                .eq(SysRolePermission::getRoleId, role.getId()))
                        .forEach(rp -> {
                            SysPermission p = permissionMapper.selectById(rp.getPermissionId());
                            if (p != null) perms.add(p);
                        });
            }
        }
        data.put("roles", roles.stream().map(SysRole::getCode).distinct().collect(Collectors.toList()));
        data.put("menus", menus.stream().distinct().collect(Collectors.toList()));
        data.put("permissions", perms.stream().map(SysPermission::getCode).distinct().collect(Collectors.toList()));
        return Result.ok("登录成功", data);
    }

    /** 租户列表，供登录页选择 */
    @GetMapping("/tenants")
    public Object tenants() {
        return Result.ok(tenantMapper.selectList(new LambdaQueryWrapper<SysTenant>()
                .eq(SysTenant::getStatus, 1)));
    }

    /** 修改密码 */
    @PostMapping("/password")
    public Object changePassword(@RequestBody Map<String, String> body) {
        String tenant = body.get("tenant");
        String username = body.get("username");
        String oldPwd = body.get("oldPassword");
        String newPwd = body.get("newPassword");
        SysAccount acc = accountService.getOne(new LambdaQueryWrapper<SysAccount>()
                .eq(SysAccount::getTenantId, tenant).eq(SysAccount::getUsername, username));
        if (acc == null) return Result.fail("账号不存在");
        if (!PasswordUtil.hash(tenant, username, oldPwd).equals(acc.getPasshash())) {
            return Result.fail("原密码不正确");
        }
        accountService.fillPassword(acc, newPwd);
        accountService.updateById(acc);
        return Result.ok("密码修改成功", null);
    }
}
