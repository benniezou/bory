package com.bory;

import java.util.TimeZone;

import org.mybatis.spring.annotation.MapperScan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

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
@MapperScan(value = "com.bory.**.mapper", nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class BoryApplication
{
    private static final Logger log = LoggerFactory.getLogger(BoryApplication.class);

    static
    {
        // Q039 时区口径收敛（会话 +08:00）：数据源 URL 已用 connectionTimeZone=Asia/Shanghai
        // + forceConnectionTimeZoneToSession=true 把 DB 会话钉在 +08:00，mapper 里的 sysdate()/
        // DEFAULT CURRENT_TIMESTAMP 落的是北京时间；但 Java 侧写库路径（MetaObjectHandler 的
        // LocalDateTime.now()、DateUtils 的 ZoneId.systemDefault() 等）取的是 JVM 默认时区——
        // 容器 host 若无 TZ（默认 UTC），同一行就会出现 start_time(Java) 与 create_time(DB) 差 8 小时。
        // 这里在类加载时把 JVM 默认时区固定为 Asia/Shanghai，使两条写入路径同口径；
        // 运维若显式传 -Duser.timezone 则尊重其选择，不覆盖。
        // 静态块同时覆盖 main 启动与 BoryServletInitializer（WAR）两条装配路径。
        if (System.getProperty("user.timezone", "").isEmpty())
        {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        }
    }

    public static void main(String[] args)
    {
        // System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(BoryApplication.class, args);
        log.info("<<<<<<<<<< 启动成功 >>>>>>>>>>");
    }
}
