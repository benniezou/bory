package com.bory.framework.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.BlockAttackInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.bory.framework.plugin.BoryPaginationInnerInterceptor;

/**
 * MyBatis-Plus 插件配置。
 *
 * 这里是本仓唯一的 InnerInterceptor 注册点：MybatisPlusInterceptor 只能有一个 bean，
 * MybatisPlusInnerInterceptorAutoConfiguration 是 @ConditionalOnMissingBean 让位的，
 * 再注册第二个会把分页拦截器拆到两个工厂链上（后一个不生效且不报错）。
 *
 * @author bory
 */
@Configuration
public class MybatisPlusConfig
{
    /**
     * 单页最大行数。与 BaseController.MAX_PAGE_SIZE 同值：
     * 应用层先夹一次（越界要记 warn 日志），拦截器再兜一次（防 service 内部自己 new Page 绕过 controller）。
     */
    private static final long MAX_PAGE_SIZE = 500L;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor()
    {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // DbType 必须显式 MYSQL：留空则每条 SQL 都向驱动问一次方言（getPageDialect 走 JDBC metadata），
        // 动态数据源下这个问题会被放大，且拿不到方言时直接抛异常
        BoryPaginationInnerInterceptor pagination = new BoryPaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(MAX_PAGE_SIZE);
        interceptor.addInnerInterceptor(pagination);
        // 乐观锁必须注册在分页之后（与 MP 官方推荐顺序一致：分页/乐观锁同层，分页在前）。
        //
        // @Version 与拦截器必须成对上/下线：MP 的 UpdateById 只按「实体上有无 @Version」决定
        // 是否在 WHERE 拼 AND version = #{MP_OPTLOCK_VERSION_ORIGINAL}（AbstractMethod.optlockVersion
        // 判的是 tableInfo.isWithVersion()），而这个参数只有本拦截器才会注入。
        // 所以只加注解不加拦截器不会退化成静默覆盖，而是 version 非 null 的每次 updateById
        // 都抛 BindingException（500）——红验证时实测为「数据处理失败，请联系管理员」。
        //
        // 这里刻意不调 setException()：那个钩子只在「实体 version 为 null」时抛，
        // 而项目里大量 new Entity(); setId(); setStatus(); updateById() 的局部更新正是 version 为 null，
        // 全局开启会让所有状态流转集体失败。冲突（0 行）由 Service 层
        // OptimisticLockUtils.checkUpdated 翻译成 409 提示。
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        // 防全表更新/删除：SQL 里漏写 WHERE 时，MySQL 会把后续条件并进 SET 表达式
        // （`SET del_flag = '2' AND arrival_id = ?` 合法且全表生效），静默改写全表。
        interceptor.addInnerInterceptor(new BlockAttackInnerInterceptor());
        return interceptor;
    }
}
