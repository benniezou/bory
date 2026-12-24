package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.canteen.base.CanteenBaseTestSupport;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealRecordLine;
import com.bory.gad.canteen.meal.domain.CanteenMealReversal;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-07 批次7B 单测共用：注册 7 张餐饮补贴/就餐/冲销/导入表实体元数据，
 * 并确保 7A 基础表实体（餐厅、餐次、菜品、供餐计划、员工资格）元数据已注册。
 */
public final class CanteenMealTestSupport {

    private CanteenMealTestSupport() {
    }

    public static void initTableInfo() {
        CanteenBaseTestSupport.initTableInfo();
        register(CanteenSubsidyRule.class);
        register(CanteenEmployeeSubsidy.class);
        register(CanteenMealRecord.class);
        register(CanteenMealRecordLine.class);
        register(CanteenMealReversal.class);
        register(CanteenMealImportBatch.class);
        register(CanteenMealImportLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("canteen-meal-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
