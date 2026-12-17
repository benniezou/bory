package com.bory.gad.report.run;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.report.catalog.domain.ReportDefinition;
import com.bory.gad.report.run.domain.ReportExportTask;
import com.bory.gad.report.run.domain.ReportQueryProfile;
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.domain.ReportRunFile;
import com.bory.gad.report.run.domain.ReportSchedule;
import com.bory.gad.report.subscribe.domain.ReportSubscription;
import com.bory.gad.report.subscribe.domain.ReportSubscriptionDelivery;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-11 批次9B 单测共用：注册本批 7 张表（及 9A 报表定义表）实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ReportRunTestSupport {

    private ReportRunTestSupport() {
    }

    public static void initTableInfo() {
        register(ReportDefinition.class);
        register(ReportQueryProfile.class);
        register(ReportRun.class);
        register(ReportRunFile.class);
        register(ReportExportTask.class);
        register(ReportSchedule.class);
        register(ReportSubscription.class);
        register(ReportSubscriptionDelivery.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-report-run-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
