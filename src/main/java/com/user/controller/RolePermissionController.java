package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.common.Result;
import com.user.entity.SysPermission;
import com.user.entity.SysRolePermission;
import com.user.mapper.SysPermissionMapper;
import com.user.mapper.SysRolePermissionMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@Service
class SysRolePermissionService extends ServiceImpl<SysRolePermissionMapper, SysRolePermission> { }

/** 角色-权限关联：/api/role-permission */
@RestController
@RequestMapping("/api/role-permission")
public class RolePermissionController extends BaseRelationController<SysRolePermission> {

    private final SysRolePermissionService service;
    private final SysPermissionMapper permissionMapper;

    public RolePermissionController(SysRolePermissionService service, SysPermissionMapper permissionMapper) {
        this.service = service;
        this.permissionMapper = permissionMapper;
    }

    @Override protected IService<SysRolePermission> service() { return service; }
    @Override protected List<String> filterKeys() { return List.of("role_id", "permission_id"); }

    /** 查询某角色已分配的权限（含权限详情） */
    @GetMapping("/permissions-of-role")
    public Object permissionsOfRole(@RequestParam Long roleId) {
        List<Long> permIds = service.list(new QueryWrapper<SysRolePermission>().eq("role_id", roleId))
                .stream().map(SysRolePermission::getPermissionId).collect(Collectors.toList());
        if (permIds.isEmpty()) return Result.ok(List.of());
        return Result.ok(permissionMapper.selectBatchIds(permIds));
    }

    /** 覆盖式设置角色权限 */
    @PostMapping("/assign")
    public Object assign(@RequestParam Long roleId, @RequestBody List<Long> permissionIds) {
        service.remove(new QueryWrapper<SysRolePermission>().eq("role_id", roleId));
        if (permissionIds != null) {
            for (Long permId : permissionIds) {
                SysRolePermission rp = new SysRolePermission();
                rp.setRoleId(roleId);
                rp.setPermissionId(permId);
                service.save(rp);
            }
        }
        return Result.ok("权限分配成功", null);
    }
}
