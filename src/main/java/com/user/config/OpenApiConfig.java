package com.user.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("系统管理后台 API")
                .description("账号 / 角色 / 权限 / 菜单 / 租户 / 用户 / 岗位 / 数据字典管理")
                .version("1.0.0"));
    }
}
