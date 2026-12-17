package com.bory.gad.base.idempotency;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 幂等记录单测共用：注册 {@link GadIdempotencyRecord} 的 TableInfo 元数据，
 * 使 Lambda 条件构造器在无 Mapper 扫描的单测环境中也能解析列名。
 */
public final class IdempotencyTestSupport {

    private IdempotencyTestSupport() {
    }

    public static void initTableInfo() {
        if (TableInfoHelper.getTableInfo(GadIdempotencyRecord.class) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("idempotency-test");
        TableInfoHelper.initTableInfo(assistant, GadIdempotencyRecord.class);
    }
}
