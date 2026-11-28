package com.user.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_user_post")
public class SysUserPost {
    private Long userId;
    private Long postId;
}
