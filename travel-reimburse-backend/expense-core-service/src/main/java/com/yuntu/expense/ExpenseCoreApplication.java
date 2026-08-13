package com.yuntu.expense;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.yuntu")
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.yuntu.**.feign")
@MapperScan("com.yuntu.expense.mapper")
public class ExpenseCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExpenseCoreApplication.class, args);
    }
}
