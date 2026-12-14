package com.bory.hrm.attendance;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * BE-03.2.1.3 冒烟测试专用引导类。
 *
 * <p>为什么不直接加载 BORY 真实应用上下文：
 * 真实 @SpringBootApplication 在 bory-admin，本测试模块刻意不依赖它；
 * 这个引导类只装配"数据源 + MyBatis-Plus + Mapper 扫描 + 分页插件"，
 * 正好覆盖七项验收里与 MP/Boot 4 兼容性相关的六项。
 *
 * <p>它验证不了的一件事，必须由真实上下文另外验：
 * <b>BORY 现有自动配置与本模块是否冲突</b>（例如平台上已有另一个
 * MybatisPlusInterceptor Bean、或 MetaObjectHandler 的填充口径）。
 * 那一项是 T0（真实上下文启动），在 bory-admin 侧另跑。
 *
 * <p>为什么 @SpringBootApplication 放在 com.bory.hrm.attendance：
 * 组件扫描基准就落在本包，不会去实例化 com.bory.hrm.*.service 下的业务 Bean。
 * 那些 Service 依赖 bory-common 的 Bean，盲目扫进来会让冒烟因无关原因失败。
 */
@SpringBootApplication
@MapperScan(basePackages = "com.bory.hrm", markerInterface = BaseMapper.class)
public class HrmSmokeTestApplication {

    public static void main(String[] args) {
        SpringApplication.run(HrmSmokeTestApplication.class, args);
    }

    /**
     * 分页插件。生产侧由 bory 的 MybatisPlusConfig 提供，冒烟侧必须自带，
     * 否则 selectPage 不带 LIMIT，测试 7 会得到全表结果而误判为"分页正常"。
     *
     * <p>这个 Bean 同时是 mybatis-plus-jsqlparser 是否真的在类路径上的探针：
     * 3.5.9 起 PaginationInnerInterceptor 依赖独立解析模块，缺了会在
     * addInnerInterceptor 时抛 NoClassDefFoundError。
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
