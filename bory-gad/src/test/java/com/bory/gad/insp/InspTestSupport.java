package com.bory.gad.insp;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.insp.domain.EamMaintenanceFile;
import com.bory.gad.insp.domain.EamMaintenanceHistory;
import com.bory.gad.insp.domain.EamMaintenanceLabor;
import com.bory.gad.insp.domain.EamMaintenanceMaterial;
import com.bory.gad.insp.domain.EamMaintenancePlan;
import com.bory.gad.insp.domain.EamMaintenancePlanEquipment;
import com.bory.gad.insp.domain.EamMaintenanceRecord;
import com.bory.gad.insp.domain.EamMaintenanceStandard;
import com.bory.gad.insp.domain.EamMaintenanceStandardItem;
import com.bory.gad.insp.domain.EamMaintTask;
import com.bory.gad.insp.domain.EamMaintenanceTaskItem;
import com.bory.gad.insp.domain.InspItem;
import com.bory.gad.insp.domain.InspItemOption;
import com.bory.gad.insp.domain.InspItemRule;
import com.bory.gad.insp.domain.InspPlan;
import com.bory.gad.insp.domain.InspPlanObject;
import com.bory.gad.insp.domain.InspPlanSchedule;
import com.bory.gad.insp.domain.InspRectification;
import com.bory.gad.insp.domain.InspRectificationLog;
import com.bory.gad.insp.domain.InspResult;
import com.bory.gad.insp.domain.InspResultFile;
import com.bory.gad.insp.domain.InspResultHistory;
import com.bory.gad.insp.domain.InspTask;
import com.bory.gad.insp.domain.InspTaskGenerationLog;
import com.bory.gad.insp.domain.InspTaskItem;
import com.bory.gad.insp.domain.InspTemplate;
import com.bory.gad.insp.domain.InspTemplateItem;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/** 统一巡检/保养引擎单测共用：注册实体元数据，供 Lambda 条件构造器解析列名。 */
public final class InspTestSupport {

    private InspTestSupport() {
    }

    public static void initTableInfo() {
        register(InspItem.class);
        register(InspItemOption.class);
        register(InspItemRule.class);
        register(InspTemplate.class);
        register(InspTemplateItem.class);
        register(InspPlan.class);
        register(InspPlanObject.class);
        register(InspPlanSchedule.class);
        register(InspTask.class);
        register(InspTaskGenerationLog.class);
        register(InspTaskItem.class);
        register(InspResult.class);
        register(InspResultFile.class);
        register(InspResultHistory.class);
        register(InspRectification.class);
        register(InspRectificationLog.class);
        register(EamMaintenanceStandard.class);
        register(EamMaintenanceStandardItem.class);
        register(EamMaintenancePlan.class);
        register(EamMaintenancePlanEquipment.class);
        register(EamMaintTask.class);
        register(EamMaintenanceTaskItem.class);
        register(EamMaintenanceMaterial.class);
        register(EamMaintenanceLabor.class);
        register(EamMaintenanceFile.class);
        register(EamMaintenanceRecord.class);
        register(EamMaintenanceHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-insp-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
