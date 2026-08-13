package com.yuntu.tenant.user.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / springdoc-openapi 接口文档配置（tenant-user-service）
 *
 * <p>访问入口：http://localhost:8081/doc.html
 *
 * <p>分组扫描 com.yuntu.tenant.user.controller 下所有 REST 接口。
 */
@Configuration
public class OpenAPIConfig {

    @Bean
    public GroupedOpenApi tenantUserGroup() {
        return GroupedOpenApi.builder()
                .group("tenant-user-service")
                .packagesToScan("com.yuntu.tenant.user.controller")
                .build();
    }

    @Bean
    public OpenAPI tenantUserOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("租户用户权限服务 API")
                        .description("云途智报 - 租户/用户/角色/部门/菜单/操作日志接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("云途技术团队"))
                        .license(new License().name("Apache 2.0")));
    }
}
