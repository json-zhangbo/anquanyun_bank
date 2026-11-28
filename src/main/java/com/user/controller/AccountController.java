package com.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.user.common.Result;
import com.user.entity.SysAccount;
import com.user.service.SysAccountService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class AccountController extends BaseCrudController<SysAccount, Long> {

    private final SysAccountService service;

    public AccountController(SysAccountService service) { this.service = service; }

    @Override protected IService<SysAccount> service() { return service; }

    @Override
    protected com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysAccount> queryWrapper(Map<String, Object> params) {
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysAccount> w =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        if (params.get("tenantId") != null && !"".equals(params.get("tenantId"))) {
            w.eq("tenant_id", params.get("tenantId"));
        }
        if (params.get("username") != null && !"".equals(params.get("username"))) {
            w.like("username", params.get("username"));
        }
        return w;
    }

    /** 新增账号（带明文密码，后端计算哈希） */
    @PostMapping("/create")
    public Object create(@RequestBody Map<String, String> body) {
        String tenant = body.get("tenantId");
        String username = body.get("username");
        String password = body.get("password");
        if (tenant == null || username == null || password == null) {
            return Result.fail("tenantId / username / password 必填");
        }
        long count = service.count(new LambdaQueryWrapper<SysAccount>()
                .eq(SysAccount::getTenantId, tenant).eq(SysAccount::getUsername, username));
        if (count > 0) return Result.fail("该租户下账号已存在");
        SysAccount acc = new SysAccount();
        acc.setTenantId(tenant);
        acc.setUsername(username);
        acc.setUserId(body.get("userId") == null ? 0L : Long.valueOf(body.get("userId")));
        acc.setStatus(1);
        service.fillPassword(acc, password);
        return service.save(acc) ? Result.ok("账号创建成功", acc) : Result.fail("账号创建失败");
    }

    /** 重置密码 */
    @PostMapping("/reset-password")
    public Object resetPassword(@RequestBody Map<String, String> body) {
        Long id = Long.valueOf(body.get("id"));
        String password = body.get("password");
        SysAccount acc = service.getById(id);
        if (acc == null) return Result.fail("账号不存在");
        service.fillPassword(acc, password);
        return service.updateById(acc) ? Result.ok("密码重置成功", null) : Result.fail("重置失败");
    }

    /** 启用 / 停用 */
    @PostMapping("/status")
    public Object changeStatus(@RequestBody Map<String, Object> body) {
        Long id = Long.valueOf(String.valueOf(body.get("id")));
        Integer status = Integer.valueOf(String.valueOf(body.get("status")));
        SysAccount acc = service.getById(id);
        if (acc == null) return Result.fail("账号不存在");
        acc.setStatus(status);
        return service.updateById(acc) ? Result.ok("状态已更新", null) : Result.fail("更新失败");
    }
}
