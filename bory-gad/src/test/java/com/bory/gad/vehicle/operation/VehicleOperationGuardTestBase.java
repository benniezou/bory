package com.bory.gad.vehicle.operation;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-08 车辆运营守卫类单测基类：注册 8 张运营表实体元数据，并沿用 {@link BaseGuardTestBase}
 * 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class VehicleOperationGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initOperationTables() {
        VehicleOperationTestSupport.initTableInfo();
    }
}
