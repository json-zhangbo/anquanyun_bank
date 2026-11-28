package com.user.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.user.entity.SysAccount;
import com.user.mapper.SysAccountMapper;
import com.user.util.PasswordUtil;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.text.SimpleDateFormat;

@Service
public class SysAccountService extends ServiceImpl<SysAccountMapper, SysAccount> {

    /** 校验登录：返回账号（密码正确、状态正常），否则 null */
    public SysAccount login(String tenant, String username, String password) {
        SysAccount acc = getOne(new LambdaQueryWrapper<SysAccount>()
                .eq(SysAccount::getTenantId, tenant)
                .eq(SysAccount::getUsername, username)
                .eq(SysAccount::getStatus, 1));
        if (acc == null) return null;
        String expected = PasswordUtil.hash(tenant, username, password);
        if (!expected.equals(acc.getPasshash())) return null;
        acc.setLastLoginAt(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        acc.setLoginFailCount(0);
        updateById(acc);
        return acc;
    }

    /** 新增账号时自动计算密码哈希与盐值 */
    public void fillPassword(SysAccount acc, String rawPassword) {
        acc.setSalt(acc.getTenantId() + ":" + acc.getUsername());
        acc.setPasshash(PasswordUtil.hash(acc.getTenantId(), acc.getUsername(), rawPassword));
    }
}
