package com.bory.fms.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApInvoiceLine;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.ApWriteoff;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArInvoiceLine;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.ArWriteoff;
import com.bory.fms.gl.domain.GlClose;
import com.bory.fms.gl.domain.GlCloseLog;
import com.bory.fms.gl.domain.GlPeriod;
import com.bory.fms.gl.domain.GlSubject;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherSource;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 纯单测没有 Spring 容器，MyBatis-Plus 的 LambdaUpdateWrapper 找不到实体元数据。
 * 用全局静态缓存初始化一次即可。
 */
public final class MybatisPlusTestSupport
{
    private static final Class<?>[] ENTITIES = {
            GlVoucher.class, GlPeriod.class, GlVoucherSource.class, GlSubject.class,
            GlClose.class, GlCloseLog.class,
            ArInvoice.class, ArInvoiceLine.class, ArReceipt.class, ArWriteoff.class,
            ApInvoice.class, ApInvoiceLine.class, ApPayment.class, ApWriteoff.class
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
