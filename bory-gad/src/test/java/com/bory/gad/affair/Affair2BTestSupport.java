package com.bory.gad.affair;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.affair.history.domain.AffairFile;
import com.bory.gad.affair.history.domain.AffairHistory;
import com.bory.gad.affair.inspection.domain.AffairInspectionItem;
import com.bory.gad.affair.inspection.domain.AffairInspectionPlan;
import com.bory.gad.affair.inspection.domain.InspectionRecord;
import com.bory.gad.affair.inspection.domain.InspectionRectification;
import com.bory.gad.affair.inspection.domain.AffairInspectionResult;
import com.bory.gad.affair.mail.domain.MailHandover;
import com.bory.gad.affair.mail.domain.MailRegister;
import com.bory.gad.affair.seal.domain.Seal;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealApplicationDetail;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-09 批次2B 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 12 张表的实体元数据。
 */
public final class Affair2BTestSupport {

    private Affair2BTestSupport() {
    }

    public static void initTableInfo() {
        register(MailRegister.class);
        register(MailHandover.class);
        register(Seal.class);
        register(SealApplication.class);
        register(SealApplicationDetail.class);
        register(SealUsageRecord.class);
        register(AffairInspectionPlan.class);
        register(AffairInspectionItem.class);
        register(InspectionRecord.class);
        register(AffairInspectionResult.class);
        register(InspectionRectification.class);
        register(AffairHistory.class);
        register(AffairFile.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("affair-test-2b");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
