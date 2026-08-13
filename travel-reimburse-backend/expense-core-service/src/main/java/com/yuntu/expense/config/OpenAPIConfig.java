package com.yuntu.expense.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / springdoc-openapi 接口文档配置（expense-core-service）
 *
 * <p>访问入口：http://localhost:8082/doc.html
 *
 * <p>分组扫描 com.yuntu.expense.controller 下所有 REST 接口。
 */
@Configuration
public class OpenAPIConfig {

    @Bean
    public GroupedOpenApi expenseCoreGroup() {
        return GroupedOpenApi.builder()
                .group("expense-core-service")
                .packagesToScan("com.yuntu.expense.controller")
                .build();
    }

    @Bean
    public OpenAPI expenseCoreOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("差旅报销核心服务 API")
                        .description("云途智报 - 报销单/出差申请/发票/企业管理端报销接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("云途技术团队"))
                        .license(new License().name("Apache 2.0")));
    }
}
