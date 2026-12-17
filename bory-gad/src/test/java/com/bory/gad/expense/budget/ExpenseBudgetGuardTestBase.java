package com.bory.gad.expense.budget;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-10 批次8B 预算域守卫类单测基类：注册预算域实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ExpenseBudgetGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initBudgetTables() {
        ExpenseBudgetTestSupport.initTableInfo();
    }
}
