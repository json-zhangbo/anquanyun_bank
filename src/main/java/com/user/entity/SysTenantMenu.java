package com.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_tenant_menu")
public class SysTenantMenu {
    private String tenantId;
    private Long menuId;
}
