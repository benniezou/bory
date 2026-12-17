package com.bory.gad.report.catalog;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.report.catalog.domain.ReportCategory;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDatasetField;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.catalog.domain.ReportDefinitionVersion;
import com.bory.gad.report.catalog.domain.ReportMetric;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-11 批次9A 报表目录单测共用：注册 6 张报表目录表（分类/定义/版本历史/数据集/数据集字段/指标）实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ReportCatalogTestSupport {

    private ReportCatalogTestSupport() {
    }

    public static void initTableInfo() {
        register(ReportCategory.class);
        register(ReportDefinition.class);
        register(ReportDefinitionVersion.class);
        register(ReportDataset.class);
        register(ReportDatasetField.class);
        register(ReportMetric.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-report-catalog-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
