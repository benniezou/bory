package com.bory.gad.expense.finance;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.expense.finance.domain.ExpenseException;
import com.bory.gad.expense.finance.domain.ExpenseFile;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-10 批次8C 行政费用财务域单测共用：注册 5 张财务表（财务交接批次/交接明细/财务对账/异常记录/附件关联）
 * 实体元数据，供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class ExpenseFinanceTestSupport {

    private ExpenseFinanceTestSupport() {
    }

    public static void initTableInfo() {
        register(ExpenseFinanceBatch.class);
        register(ExpenseFinanceBatchLine.class);
        register(ExpenseReconciliation.class);
        register(ExpenseException.class);
        register(ExpenseFile.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("gad-expense-finance-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
