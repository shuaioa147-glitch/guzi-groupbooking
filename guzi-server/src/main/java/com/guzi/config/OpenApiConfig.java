package com.guzi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j + OpenAPI 3 接口文档配置类
 * 增强：配置了全局 Authorization 请求头，方便在文档页面里直接携带 Token 调试需要登录的接口。
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "Authorization";

    @Bean
    public OpenAPI guziOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("谷子拼团排表与合箱履约系统 API 文档")
                        .version("1.0.0")
                        .description("基于 Spring Boot 3 + MyBatis-Plus + Redis/Redisson + Sa-Token + FastExcel 构建")
                        .contact(new Contact().name("后端开发")))
                // 声明全局请求头认证方式：Authorization
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .description("登录接口返回的 tokenValue，直接粘贴即可")));
    }
}
