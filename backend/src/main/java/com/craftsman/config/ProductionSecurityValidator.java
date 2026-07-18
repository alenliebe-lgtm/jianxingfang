package com.craftsman.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.annotation.PostConstruct;

/**
 * 生产环境启动时校验关键安全配置
 */
@Component
@Profile("prod")
public class ProductionSecurityValidator {

    @Value("${jwt.secret:}")
    private String jwtSecret;

    @Value("${spring.datasource.password:}")
    private String dbPassword;

    @PostConstruct
    void validate() {
        if (!StringUtils.hasText(jwtSecret) || jwtSecret.length() < 32) {
            throw new IllegalStateException("生产环境必须设置 JWT_SECRET（至少 32 字符）");
        }
        if (!StringUtils.hasText(dbPassword)) {
            throw new IllegalStateException("生产环境必须设置 DB_PASSWORD");
        }
    }
}
