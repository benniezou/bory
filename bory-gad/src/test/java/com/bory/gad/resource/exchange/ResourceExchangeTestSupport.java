package com.bory.gad.resource.exchange;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceBatch;
import com.bory.gad.resource.archive.domain.ResourceStatusHistory;
import com.bory.gad.resource.archive.domain.ResourceVersion;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.exchange.domain.ResourceExportTask;
import com.bory.gad.resource.exchange.domain.ResourceImportBatch;
import com.bory.gad.resource.exchange.domain.ResourceImportLine;
import com.bory.gad.resource.exchange.domain.ResourceQueryProfile;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * GAD-03 批次4C2 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册导入导出/查询方案表及复用的 4B/4A 实体元数据。
 */
final class ResourceExchangeTestSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ResourceExchangeTestSupport() {
    }

    static void initTableInfo() {
        register(ResourceImportBatch.class);
        register(ResourceImportLine.class);
        register(ResourceExportTask.class);
        register(ResourceQueryProfile.class);
        register(ResourceArchive.class);
        register(ResourceBatch.class);
        register(ResourceVersion.class);
        register(ResourceStatusHistory.class);
        register(ResourceCategory.class);
    }

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("resource-exchange-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
