package com.bory.eam.inspection;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.eam.maintenance.domain.EamMaintenanceFile;
import com.bory.eam.maintenance.domain.EamMaintenanceHistory;
import com.bory.eam.maintenance.domain.EamMaintenanceLabor;
import com.bory.eam.maintenance.domain.EamMaintenanceMaterial;
import com.bory.eam.maintenance.domain.EamMaintenancePlan;
import com.bory.eam.maintenance.domain.EamMaintenancePlanEquipment;
import com.bory.eam.maintenance.domain.EamMaintenanceRecord;
import com.bory.eam.maintenance.domain.EamMaintenanceStandard;
import com.bory.eam.maintenance.domain.EamMaintenanceStandardItem;
import com.bory.eam.maintenance.domain.EamMaintTask;
import com.bory.eam.maintenance.domain.EamMaintenanceTaskItem;
import com.bory.eam.inspection.domain.InspItem;
import com.bory.eam.inspection.domain.InspItemOption;
import com.bory.eam.inspection.domain.InspItemRule;
import com.bory.eam.inspection.domain.InspPlan;
import com.bory.eam.inspection.domain.InspPlanObject;
import com.bory.eam.inspection.domain.InspPlanSchedule;
import com.bory.eam.inspection.domain.InspRectification;
import com.bory.eam.inspection.domain.InspRectificationLog;
import com.bory.eam.inspection.domain.InspResult;
import com.bory.eam.inspection.domain.InspResultFile;
import com.bory.eam.inspection.domain.InspResultHistory;
import com.bory.eam.inspection.domain.InspTask;
import com.bory.eam.inspection.domain.InspTaskGenerationLog;
import com.bory.eam.inspection.domain.InspTaskItem;
import com.bory.eam.inspection.domain.InspTemplate;
import com.bory.eam.inspection.domain.InspTemplateItem;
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
