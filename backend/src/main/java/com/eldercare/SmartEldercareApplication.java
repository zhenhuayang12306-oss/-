package com.eldercare;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 基于 Spring Boot 3 的智慧社区居家养老互助服务系统启动类
 */
@SpringBootApplication
@MapperScan("com.eldercare.module.*.mapper")
@EnableScheduling
public class SmartEldercareApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartEldercareApplication.class, args);
    }
}
