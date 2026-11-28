package com.bankand.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI().info(new Info()
                .title("消息服务 API")
                .description("RabbitMQ 消息收发 / EVO 平台鉴权 / 事件订阅")
                .version("1.0.0"));
    }
}
