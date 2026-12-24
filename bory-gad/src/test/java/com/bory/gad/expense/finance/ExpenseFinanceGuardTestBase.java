package com.bory.gad.expense.finance;

import com.bory.gad.expense.base.ExpenseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-10 批次8C 财务域守卫类单测基类：在 8A 基类注册费用单表的基础上追加注册 5 张财务表实体元数据，
 * 并沿用 {@link ExpenseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ExpenseFinanceGuardTestBase extends ExpenseGuardTestBase {

    @BeforeAll
    protected static void initFinanceTables() {
        ExpenseFinanceTestSupport.initTableInfo();
    }
}
