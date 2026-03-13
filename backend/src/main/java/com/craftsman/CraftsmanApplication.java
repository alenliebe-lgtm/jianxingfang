package com.craftsman;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 匠心坊后端系统启动类
 * 
 * @author Craftsman Team
 */
@SpringBootApplication
public class CraftsmanApplication {

    public static void main(String[] args) {
        SpringApplication.run(CraftsmanApplication.class, args);
        System.out.println("========================================");
        System.out.println("  匠心坊后端系统启动成功！");
        System.out.println("  访问地址: http://localhost:8080");
        System.out.println("========================================");
    }
}
