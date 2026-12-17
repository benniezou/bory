package com.bory.gad.expense.budget;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-10 批次8B 预算域单测共用：注册预算/预算调整/预算流水及 8A 依赖表实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ExpenseBudgetTestSupport {

    private ExpenseBudgetTestSupport() {
    }

    public static void initTableInfo() {
        register(ExpenseCategory.class);
        register(ExpenseBudgetPeriod.class);
        register(ExpenseBudget.class);
        register(ExpenseBudgetAdjustment.class);
        register(ExpenseBudgetTransaction.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-expense-budget-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
