package com.bory.gad.canteen.finance;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-07 批次7C 守卫类单测基类：注册 7C 新增 3 张实体表及 7A/7B 依赖表元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class CanteenFinanceGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initFinanceTables() {
        CanteenFinanceTestSupport.initTableInfo();
    }
}
