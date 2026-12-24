package com.bory.gad.canteen.meal;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-07 批次7B 守卫类单测基类：注册 7B 新增 7 张实体表及 7A 基础表元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class CanteenMealGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMealTables() {
        CanteenMealTestSupport.initTableInfo();
    }
}
