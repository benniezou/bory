package com.bory.gad.resource.allocation;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-03 批次4C1 守卫类单测基类：注册 8 张分配/交接/回收/历史表及 4B 档案/归属/地点历史实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ResourceAllocationGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initAllocationTables() {
        ResourceAllocationTestSupport.initTableInfo();
    }
}
