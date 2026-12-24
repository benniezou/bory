package com.bory.gad.expense.allocation;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.expense.allocation.domain.ExpenseAllocation;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationLine;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-10 批次8B 费用分摊域单测共用：注册分摊规则/分摊单/分摊明细及 8A 依赖表实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ExpenseAllocationTestSupport {

    private ExpenseAllocationTestSupport() {
    }

    public static void initTableInfo() {
        register(ExpenseCategory.class);
        register(ExpenseBudgetPeriod.class);
        register(ExpenseBill.class);
        register(ExpenseAllocationRule.class);
        register(ExpenseAllocation.class);
        register(ExpenseAllocationLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-expense-allocation-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
