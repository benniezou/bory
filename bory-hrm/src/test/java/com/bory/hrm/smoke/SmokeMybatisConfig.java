package com.bory.hrm.smoke;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

/**
 * 冒烟工程拦截器：使用 MP 原生 PaginationInnerInterceptor 验证分页与 jsqlparser count SQL。
 *
 * <p>真实 BORY 应用装配的是 BoryPaginationInnerInterceptor（越界回最后一页，maxLimit=500），
 * 该变体与装配顺序归 T0 验证，不在本冒烟工程内模拟。</p>
 */
@Configuration
public class SmokeMybatisConfig
{
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor()
    {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
