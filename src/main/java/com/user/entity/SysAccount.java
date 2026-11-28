package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_account")
public class SysAccount {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long userId;
    private String username;
    private String passhash;
    private String salt;
    private Integer status;
    private Integer loginFailCount;
    private String lastLoginAt;
    private String createdAt;
    private String updatedAt;
}
