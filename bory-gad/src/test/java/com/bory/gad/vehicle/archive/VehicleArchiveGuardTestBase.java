package com.bory.gad.vehicle.archive;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-08 车辆档案守卫类单测基类：注册 7 张档案表实体元数据，并沿用 {@link BaseGuardTestBase}
 * 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class VehicleArchiveGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initArchiveTables() {
        VehicleArchiveTestSupport.initTableInfo();
    }
}
