package com.bory.gad.report.snapshot;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.report.catalog.domain.ReportDataset;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.governance.domain.ReportAccessAudit;
import com.bory.gad.report.governance.domain.ReportDataQualityCheck;
import com.bory.gad.report.governance.domain.ReportPermission;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryBatch;
import com.bory.gad.report.snapshot.domain.ReportGroupSummaryLine;
import com.bory.gad.report.snapshot.domain.ReportSnapshotBatch;
import com.bory.gad.report.snapshot.domain.ReportSnapshotData;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 批次9C 单测 TableInfo 注册支撑：Lambda Wrapper 列解析依赖 TableInfo 缓存。
 */
final class ReportSnapshotTestSupport {

    private ReportSnapshotTestSupport() {
    }

    static void initTableInfo() {
        register(ReportSnapshotBatch.class);
        register(ReportSnapshotData.class);
        register(ReportGroupSummaryBatch.class);
        register(ReportGroupSummaryLine.class);
        register(ReportDefinition.class);
        register(ReportDataset.class);
        register(ReportRun.class);
        register(ReportPermission.class);
        register(ReportAccessAudit.class);
        register(ReportDataQualityCheck.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-report-snapshot-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
