package com.bory.gad.canteen.base;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-07 批次7A 守卫类单测基类：注册 11 张员工餐厅基础档案与历史表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class CanteenBaseGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initCanteenTables() {
        CanteenBaseTestSupport.initTableInfo();
    }
}
