package com.bory;

import org.mybatis.spring.annotation.MapperScan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;

/**
 * 启动程序
 *
 * @author bory
 */
@SpringBootApplication(exclude = { DataSourceAutoConfiguration.class })
// MyBatis-Plus 统一通配扫描：所有模块的 Mapper 接口均位于 com.bory.<模块>.mapper（含多级子包），
// 通配模式在新增/重命名模块（如 inv → inventory）时无需同步维护包列表。
// 扫描声明必须在装配层（bory-admin）：只有这里同时依赖 system/quartz/dataproc，
// 放在 bory-framework 会因跨模块包不存在而误报“找不到 Bean”。
@MapperScan("com.bory.**.mapper")
public class BoryApplication
{
    private static final Logger log = LoggerFactory.getLogger(BoryApplication.class);

    public static void main(String[] args)
    {
        // System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(BoryApplication.class, args);
        log.info("<<<<<<<<<< 启动成功 >>>>>>>>>>");
    }
}
