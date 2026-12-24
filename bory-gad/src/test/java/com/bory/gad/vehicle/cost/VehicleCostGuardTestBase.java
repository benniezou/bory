package com.bory.gad.vehicle.cost;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-08 批次3C 费用/维修守卫类单测基类：注册 9 张新表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class VehicleCostGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initCostTables() {
        VehicleCostSafetyTestSupport.initTableInfo();
    }
}
