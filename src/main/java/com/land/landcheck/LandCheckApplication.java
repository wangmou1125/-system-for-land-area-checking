package com.land.landcheck;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 农村耕地确权土地面积核查系统启动类。
 *
 * <p>Spring Boot 应用入口，默认监听 8080 端口；启动后同时提供 REST 接口
 * 与 {@code src/main/resources/static} 下的前端页面。</p>
 */
@SpringBootApplication
public class LandCheckApplication {

    public static void main(String[] args) {
        SpringApplication.run(LandCheckApplication.class, args);
    }

}
