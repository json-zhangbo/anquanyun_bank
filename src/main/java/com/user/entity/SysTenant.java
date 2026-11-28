package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_tenant")
public class SysTenant {
    @TableId(type = IdType.INPUT)
    private String id;
    private String name;
    private String plan;
    private String profile;
    private Integer status;
    private String createdAt;
    private String updatedAt;
}
