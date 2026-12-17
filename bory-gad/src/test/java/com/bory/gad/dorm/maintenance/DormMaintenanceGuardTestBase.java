package com.bory.gad.dorm.maintenance;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-06 批次6C 维修域守卫类单测基类：注册 6A + 6C 维修表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class DormMaintenanceGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initDormMaintenanceTables() {
        DormMaintenanceTestSupport.initTableInfo();
    }
}
