package com.bory.gad.resource.archive;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceAttributeValue;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceConversion;
import com.bory.gad.resource.archive.domain.ResourceConversionLine;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import com.bory.gad.resource.archive.domain.ResourceSource;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-03 批次4B 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 10 张档案/批次/转换表的实体元数据。
 */
public final class ResourceArchiveTestSupport {

    private ResourceArchiveTestSupport() {
    }

    public static void initTableInfo() {
        register(ResourceArchive.class);
        register(ResourceBatch.class);
        register(ResourceAttributeValue.class);
        register(ResourceVersion.class);
        register(ResourceStatusHistory.class);
        register(ResourceSource.class);
        register(ResourceLocationHistory.class);
        register(ResourceOwnership.class);
        register(ResourceConversion.class);
        register(ResourceConversionLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("resource-archive-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
