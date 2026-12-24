package com.bory.gad.vehicle.history;

import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.vehicle.cost.VehicleCostSafetyTestSupport;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-08 批次3C 业务历史守卫类单测基类：注册 9 张新表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class VehicleHistoryGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initHistoryTables() {
        VehicleCostSafetyTestSupport.initTableInfo();
    }
}
