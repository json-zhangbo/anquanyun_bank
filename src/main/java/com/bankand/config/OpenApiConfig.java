package com.bankand.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("消息服务 API")
                        .description("所有 /api/** 接口统一 HMAC-SHA256 签名鉴权：X-Timestamp + X-Nonce + X-Signature；含第三方推送、传感器接入、小盒子上报与图片上传")
                        .version("1.0.0"))
                .servers(List.of(new Server()
                        .url("https://47.92.80.247")
                        .description("生产环境")));
    }
}
