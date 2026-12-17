package com.bory.gad.expense.base;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.domain.ExpensePolicy;
import com.bory.gad.expense.bill.domain.ExpenseAdjustment;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.domain.ExpenseBillLine;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-10 批次8A 行政费用单测共用：注册 6 张费用表（分类/政策/预算期间/费用单/明细/调整冲销）实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ExpenseTestSupport {

    private ExpenseTestSupport() {
    }

    public static void initTableInfo() {
        register(ExpenseCategory.class);
        register(ExpensePolicy.class);
        register(ExpenseBudgetPeriod.class);
        register(ExpenseBill.class);
        register(ExpenseBillLine.class);
        register(ExpenseAdjustment.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-expense-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
