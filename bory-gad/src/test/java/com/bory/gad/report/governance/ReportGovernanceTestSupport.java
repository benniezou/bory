package com.bory.gad.report.governance;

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
 * 批次9C 治理域单测 TableInfo 注册支撑。
 */
final class ReportGovernanceTestSupport {

    private ReportGovernanceTestSupport() {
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
        assistant.setCurrentNamespace("gad-report-governance-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
