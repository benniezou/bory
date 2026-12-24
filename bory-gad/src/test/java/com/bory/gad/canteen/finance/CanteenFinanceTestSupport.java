package com.bory.gad.canteen.finance;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.canteen.finance.domain.CanteenExpenseSyncLog;
import com.bory.gad.canteen.meal.CanteenMealTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-07 批次7C 单测共用：注册 3 张餐厅财务表实体元数据，
 * 并确保 7A/7B 既有实体（餐厅、餐次、员工就餐资格、就餐记录等）元数据已注册。
 */
public final class CanteenFinanceTestSupport {

    private CanteenFinanceTestSupport() {
    }

    public static void initTableInfo() {
        CanteenMealTestSupport.initTableInfo();
        register(CanteenExpense.class);
        register(CanteenExpenseSyncLog.class);
        register(CanteenDailyStatistics.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("canteen-finance-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
