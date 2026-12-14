package com.bory.hrm.attendance;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 测试 1：Spring Boot 启动 + MyBatis-Plus 自动装配。
 *
 * <p>这一项失败通常只有一个原因：坐标还是 mybatis-plus-boot-starter（Boot 2/3 版），
 * Boot 4 不读 spring.factories 里的自动配置条目，SqlSessionFactory 根本不会创建。
 *
 * <p>门禁：仅当 -Dhrm.smoke=true 时执行（由 scripts/quality-gates/hrm-smoke.sh 传入），
 * 常规 mvn test/verify 跳过，不依赖本地数据库。
 */
@SpringBootTest(classes = HrmSmokeTestApplication.class)
@ActiveProfiles("hrm-smoke")
@EnabledIfSystemProperty(named = "hrm.smoke", matches = "true")
class HrmBoot4SmokeTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private SqlSessionFactory sqlSessionFactory;

    @Test
    @DisplayName("T1 上下文可启动，DataSource 与 SqlSessionFactory 均已装配")
    void contextLoadsAndMybatisPlusAutowired() {
        assertNotNull(dataSource, "DataSource 未装配：检查 spring.datasource 配置");
        assertNotNull(sqlSessionFactory,
                "SqlSessionFactory 未装配：几乎可以确定 MyBatis-Plus Starter 用错了坐标或版本");
    }
}
