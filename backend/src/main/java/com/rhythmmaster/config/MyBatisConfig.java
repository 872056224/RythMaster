package com.rhythmmaster.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan("com.rhythmmaster.dao")
public class MyBatisConfig {
    // MyBatis configuration is handled by Spring Boot auto-configuration
    // with settings in application.yml (mybatis.* properties)
    // @MapperScan enables scanning of @Mapper interfaces in the dao package
}
