package com.bory.fms.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.fms.domain.FmGlPeriod;
import com.bory.fms.domain.FmGlSubject;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherSource;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 纯单测没有 Spring 容器，MyBatis-Plus 的 LambdaUpdateWrapper 找不到实体元数据。
 * 用全局静态缓存初始化一次即可。
 */
public final class MybatisPlusTestSupport
{
    private MybatisPlusTestSupport()
    {
    }

    public static void initLambdaCache()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FmGlVoucher.class);
        TableInfoHelper.initTableInfo(assistant, FmGlPeriod.class);
        TableInfoHelper.initTableInfo(assistant, FmGlVoucherSource.class);
        TableInfoHelper.initTableInfo(assistant, FmGlSubject.class);
    }
}
