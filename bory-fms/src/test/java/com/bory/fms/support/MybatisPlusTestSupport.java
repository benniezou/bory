package com.bory.fms.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApInvoiceLine;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmApWriteoff;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArInvoiceLine;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.FmArWriteoff;
import com.bory.fms.domain.FmGlClose;
import com.bory.fms.domain.FmGlCloseLog;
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
    private static final Class<?>[] ENTITIES = {
            FmGlVoucher.class, FmGlPeriod.class, FmGlVoucherSource.class, FmGlSubject.class,
            FmGlClose.class, FmGlCloseLog.class,
            FmArInvoice.class, FmArInvoiceLine.class, FmArReceipt.class, FmArWriteoff.class,
            FmApInvoice.class, FmApInvoiceLine.class, FmApPayment.class, FmApWriteoff.class
    };

    private MybatisPlusTestSupport()
    {
    }

    public static void initLambdaCache()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        for (Class<?> entity : ENTITIES)
        {
            TableInfoHelper.initTableInfo(assistant, entity);
        }
    }
}
