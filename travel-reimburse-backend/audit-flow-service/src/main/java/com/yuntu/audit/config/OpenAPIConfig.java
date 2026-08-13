package com.yuntu.audit.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / springdoc-openapi 接口文档配置（audit-flow-service）
 *
 * <p>访问入口：http://localhost:8083/doc.html
 *
 * <p>分组扫描 com.yuntu.audit.controller 下所有 REST 接口。
 */
@Configuration
public class OpenAPIConfig {

    @Bean
    public GroupedOpenApi auditFlowGroup() {
        return GroupedOpenApi.builder()
                .group("audit-flow-service")
                .packagesToScan("com.yuntu.audit.controller")
                .build();
    }

    @Bean
    public OpenAPI auditFlowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("审批流转服务 API")
                        .description("云途智报 - 审批记录/审批规则/审批操作/管理看板接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("云途技术团队"))
                        .license(new License().name("Apache 2.0")));
    }
}
