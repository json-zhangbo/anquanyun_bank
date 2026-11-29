package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.SysRole;
import com.user.entity.SysUserRole;
import com.user.mapper.SysRoleMapper;
import com.user.mapper.SysUserRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Service
class SysUserRoleService extends ServiceImpl<SysUserRoleMapper, SysUserRole> { }
@Service
class SysRoleQueryService extends ServiceImpl<SysRoleMapper, SysRole> { }

/** 用户-角色关联：/api/user-role */
@RestController
@RequestMapping("/api/user-role")
public class UserRoleController extends BaseRelationController<SysUserRole> {

    private final SysUserRoleService service;
    private final SysRoleQueryService roleService;

    public UserRoleController(SysUserRoleService service, SysRoleQueryService roleService) {
        this.service = service;
        this.roleService = roleService;
    }

    @Override protected IService<SysUserRole> service() { return service; }
    @Override protected List<String> filterKeys() { return List.of("user_id", "role_id"); }

    /** 查询某用户已分配的角色（含角色详情） */
    @GetMapping("/roles-of-user")
    public Object rolesOfUser(@RequestParam Long userId) {
        List<Long> roleIds = service.list(new QueryWrapper<SysUserRole>().eq("user_id", userId))
                .stream().map(SysUserRole::getRoleId).collect(Collectors.toList());
        if (roleIds.isEmpty()) return Result.ok(List.of());
        return Result.ok(roleService.list(new QueryWrapper<SysRole>().in("id", roleIds)));
    }

    /** 覆盖式设置用户角色 */
    @PostMapping("/assign")
    public Object assign(@RequestParam Long userId, @RequestBody List<Long> roleIds) {
        service.remove(new QueryWrapper<SysUserRole>().eq("user_id", userId));
        if (roleIds != null) {
            for (Long roleId : roleIds) {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(roleId);
                service.save(ur);
            }
        }
        return Result.ok("角色分配成功", null);
    }
}
