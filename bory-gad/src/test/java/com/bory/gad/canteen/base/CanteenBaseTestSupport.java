package com.bory.gad.canteen.base;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenArea;
import com.bory.gad.canteen.base.domain.CanteenBusinessHistory;
import com.bory.gad.canteen.base.domain.CanteenDish;
import com.bory.gad.canteen.base.domain.CanteenDishCategory;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenMenu;
import com.bory.gad.canteen.base.domain.CanteenMenuLine;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-07 批次7A 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 11 张员工餐厅基础与历史表的实体元数据。
 */
public final class CanteenBaseTestSupport {

    private CanteenBaseTestSupport() {
    }

    public static void initTableInfo() {
        register(Canteen.class);
        register(CanteenArea.class);
        register(CanteenMealPeriod.class);
        register(CanteenDishCategory.class);
        register(CanteenDish.class);
        register(CanteenMenu.class);
        register(CanteenMenuLine.class);
        register(CanteenServicePlan.class);
        register(CanteenEligibilityRule.class);
        register(CanteenEmployeeEligibility.class);
        register(CanteenBusinessHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("canteen-base-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
