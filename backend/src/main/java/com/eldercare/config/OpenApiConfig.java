package com.eldercare.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 / Swagger UI 在线接口文档配置（支持全局 Bearer JWT 鉴权调试）
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "BearerAuth";

    @Bean
    public OpenAPI smartEldercareOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("时邻 · 智慧社区居家养老互助服务系统 API")
                        .description("基于 Spring Boot 3 的社区居家养老互助平台后端接口文档，覆盖多角色 RBAC、无手机老人档案、离线四维智能派单、Redisson 并发抢单、防作弊履约复核、时间银行双指标账本与动态脱敏审计。")
                        .version("v1.0.0")
                        .contact(new Contact().name("Smart Eldercare Project")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("先调用 /api/v1/auth/login 获取 accessToken，再填入此处（无需手写 Bearer 前缀）")));
    }
}
