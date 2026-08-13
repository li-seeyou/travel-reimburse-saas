package com.yuntu.finance.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / springdoc-openapi 接口文档配置（finance-settle-service）
 *
 * <p>访问入口：http://localhost:8084/doc.html
 *
 * <p>分组扫描 com.yuntu.finance.controller 下所有 REST 接口。
 */
@Configuration
public class OpenAPIConfig {

    @Bean
    public GroupedOpenApi financeSettleGroup() {
        return GroupedOpenApi.builder()
                .group("finance-settle-service")
                .packagesToScan("com.yuntu.finance.controller")
                .build();
    }

    @Bean
    public OpenAPI financeSettleOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("财务结算服务 API")
                        .description("云途智报 - 付款/预算/银行卡/关账/对账/统计/报表接口文档")
                        .version("1.0.0")
                        .contact(new Contact().name("云途技术团队"))
                        .license(new License().name("Apache 2.0")));
    }
}
