package com.bory.t0;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.bory.framework.config.BoryMetaObjectHandler;
import com.bory.framework.plugin.BoryPaginationInnerInterceptor;
import com.bory.hrm.attendance.mapper.HrShiftMapper;
import com.bory.hrm.organization.mapper.HrOrgMapper;
import com.bory.hrm.person.mapper.HrEmployeeMapper;
import com.bory.hrm.position.mapper.HrJobLevelMapper;
import com.bory.system.mapper.SysUserMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T0-1 / T0-4 / T0-5 — 真实 bory-admin 容器启动后的平台装配面。
 *
 * <p>回答三件事：容器能不能起来；起来之后 MP 的拦截器链与审计填充器是不是平台那一份（而不是
 * 冒烟工程自建的那一份）；全量 {@code @MapperScan("com.bory.**.mapper")} 之下 HRM 的 Mapper
 * 到底有没有被注册。</p>
 */
class T0PlatformContextTest extends T0PlatformTestSupport {

    @Test
    @DisplayName("T0-5 真实 BoryApplication 容器启动，DataSource 与 SqlSessionFactory 均已装配")
    void realApplicationContextBoots() {
        assertNotNull(sqlSessionFactory, "SqlSessionFactory 缺失：Boot 4 下 MyBatis-Plus Starter 未装配");
        assertNotNull(requireDataSource(), "DataSource 缺失");
        List<String> active = List.of(environment.getActiveProfiles());
        assertTrue(active.contains("druid") && active.contains("t0"),
                "profile 未按预期叠加，实际=" + active);
        // 平台侧只应有一份 SqlSessionFactory：出现第二份说明存在并行的 ORM 配置源
        assertEquals(1, context.getBeanNamesForType(org.apache.ibatis.session.SqlSessionFactory.class).length,
                "SqlSessionFactory bean 不唯一，自动配置存在多源");
    }

    @Test
    @DisplayName("T0-1 MybatisPlusInterceptor 唯一，且内层顺序为 分页 → 乐观锁")
    void interceptorChainIsPlatformOrder() {
        String[] names = context.getBeanNamesForType(MybatisPlusInterceptor.class);
        assertEquals(1, names.length, "MybatisPlusInterceptor bean 数为 " + names.length
                + "；出现第二份（例如冒烟配置类被扫进容器）会让 @ConditionalOnMissingBean 的自动装配失效");

        List<InnerInterceptor> inner = platformInnerInterceptors();
        assertEquals(2, inner.size(), "内层拦截器数量应为 2（分页 + 乐观锁），实际=" + inner);
        assertInstanceOf(BoryPaginationInnerInterceptor.class, inner.get(0),
                "第 1 位必须是平台自有分页拦截器（决定越界语义），实际=" + inner.get(0).getClass());
        assertInstanceOf(OptimisticLockerInnerInterceptor.class, inner.get(1),
                "第 2 位必须是乐观锁拦截器，实际=" + inner.get(1).getClass());

        // 拦截器链确实挂到了 SqlSessionFactory 上，而不只是躺在容器里
        List<Interceptor> plugins = sqlSessionFactory.getConfiguration().getInterceptors();
        assertTrue(plugins.stream().anyMatch(p -> p == platformInterceptor()),
                "MybatisPlusInterceptor 未注册进 MyBatis Configuration.interceptors，实际=" + plugins);
    }

    @Test
    @DisplayName("T0-1 MetaObjectHandler 唯一且为 BoryMetaObjectHandler，并由 GlobalConfig 持有")
    void auditFillHandlerIsPlatformImpl() {
        String[] names = context.getBeanNamesForType(com.baomidou.mybatisplus.core.handlers.MetaObjectHandler.class);
        assertEquals(1, names.length, "MetaObjectHandler bean 数为 " + names.length + "，填充口径将出现多源");
        assertInstanceOf(BoryMetaObjectHandler.class, platformMetaObjectHandler(),
                "实际填充器不是平台实现，审计列口径无法按 §7.2 推定");

        GlobalConfig globalConfig = GlobalConfigUtils.getGlobalConfig(sqlSessionFactory.getConfiguration());
        assertSame(platformMetaObjectHandler(), globalConfig.getMetaObjectHandler(),
                "SqlSessionFactory 使用的 MetaObjectHandler 与容器里的平台实现不是同一个实例");
    }

    @Test
    @DisplayName("T0-1 mybatis-plus 配置段是全仓唯一 ORM 配置源（逻辑删除/主键/驼峰）")
    void mybatisPlusPropertiesAreEffective() {
        Configuration cfg = sqlSessionFactory.getConfiguration();
        GlobalConfig globalConfig = GlobalConfigUtils.getGlobalConfig(cfg);

        assertTrue(cfg.isMapUnderscoreToCamelCase(), "map-underscore-to-camel-case 未生效，SELECT * 落实体将缺字段");
        assertEquals("0", globalConfig.getDbConfig().getLogicNotDeleteValue(), "未删除值口径变化");
        assertEquals("2", globalConfig.getDbConfig().getLogicDeleteValue(),
                "逻辑删除值必须是 '2'（本库 del_flag 口径），否则删除影响 0 行且接口仍返回成功");
        assertEquals(IdType.AUTO, globalConfig.getDbConfig().getIdType(),
                "全局主键策略必须是 AUTO，否则 sys_user 这类自增主键会被发雪花号");
    }

    @Test
    @DisplayName("T0-4 全量 @MapperScan 下 HRM Mapper 与平台 Mapper 均唯一注册（含无 @Mapper 注解的接口）")
    void hrmMappersInjectedUnderFullMapperScan() {
        // HrShiftMapper 刻意不加 @Mapper，只靠 @MapperScan("com.bory.**.mapper") 命中
        assertSingleBean(HrShiftMapper.class);
        assertSingleBean(HrJobLevelMapper.class);
        assertSingleBean(HrOrgMapper.class);
        assertSingleBean(HrEmployeeMapper.class);
        assertSingleBean(SysUserMapper.class);

        assertNotNull(context.getBean(HrShiftMapper.class), "HRM Mapper 未注入：通配 scan 未覆盖 com.bory.hrm.*.mapper");

        // MyBatis 自己的注册表才是权威口径：@MapperScan 命中了哪些接口，一目了然
        Collection<Class<?>> registered = sqlSessionFactory.getConfiguration().getMapperRegistry().getMappers();
        long hrmMappers = registered.stream()
                .filter(mapperClass -> mapperClass.getName().startsWith("com.bory.hrm."))
                .count();
        assertTrue(registered.size() > 300,
                "MyBatis 已注册 Mapper 仅 " + registered.size() + " 个，全量 @MapperScan 未铺开（仓内 *Mapper 接口约 370 个）");
        assertEquals(18, hrmMappers,
                "HRM 侧注册的 Mapper 接口数应为 18（bory-hrm/src/main 的 mapper 包），实际=" + hrmMappers);
        System.out.println("[T0-1][EVID] MyBatis MapperRegistry 已注册 " + registered.size()
                + " 个接口，其中 com.bory.hrm.* = " + hrmMappers);
        assertTrue(registered.contains(HrShiftMapper.class),
                "无 @Mapper 注解的 HrShiftMapper 未被通配 scan 命中：只能依赖 markerInterface 扫描，"
                        + "说明生产侧 @MapperScan 口径与冒烟侧不一致");
    }

    private void assertSingleBean(Class<?> type) {
        String[] names = context.getBeanNamesForType(type);
        assertEquals(1, names.length,
                type.getSimpleName() + " 注册了 " + names.length + " 个 bean，"
                        + "@Mapper 注解与 @MapperScan 重复注册或扫描范围重叠");
    }
}
