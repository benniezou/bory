package com.bory.gad.dorm.inspection;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.base.DormBaseTestSupport;
import com.bory.gad.dorm.inspection.domain.DormInspection;
import com.bory.gad.dorm.inspection.domain.DormInspectionItem;
import com.bory.gad.dorm.inspection.domain.DormInspectionPlan;
import com.bory.gad.dorm.inspection.domain.DormInspectionResult;
import com.bory.gad.dorm.inspection.domain.DormRectification;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6C 检查/整改域单测共用：注册 6A 的 8 张基础/历史表实体 + 检查计划、检查项目、
 * 检查记录、检查结果明细、整改任务 5 张表实体元数据，供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class DormInspectionTestSupport {

    private DormInspectionTestSupport() {
    }

    public static void initTableInfo() {
        DormBaseTestSupport.initTableInfo();
        register(DormInspectionPlan.class);
        register(DormInspectionItem.class);
        register(DormInspection.class);
        register(DormInspectionResult.class);
        register(DormRectification.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-inspection-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
