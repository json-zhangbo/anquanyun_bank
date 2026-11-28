package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private String userNo;
    private String name;
    private String mobile;
    private String email;
    private Integer gender;
    private Integer status;
    private String createdAt;
    private String updatedAt;
}
