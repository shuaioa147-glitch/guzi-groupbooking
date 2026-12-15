package com.guzi;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 整个后端项目的唯一启动入口
 * 在 IDEA 里点击左侧绿色三角形运行 main 方法，Spring Boot 就会启动内嵌 Tomcat 服务器。
 */
@Slf4j
@EnableScheduling
@MapperScan("com.guzi.mapper")
@SpringBootApplication
public class GuziApplication {

    public static void main(String[] args) {
        SpringApplication.run(GuziApplication.class, args);
        log.info("=========================================================");
        log.info("谷子拼团排表与合箱履约系统 启动成功！");
        log.info("Knife4j 接口文档地址: http://localhost:8080/doc.html");
        log.info("=========================================================");
    }
}
