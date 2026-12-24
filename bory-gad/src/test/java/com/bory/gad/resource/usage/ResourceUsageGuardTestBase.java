package com.bory.gad.resource.usage;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-03 批次4D 守卫类单测基类：注册 7 张使用表及 4B 档案、4C1 分配关系实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ResourceUsageGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initUsageTables() {
        ResourceUsageTestSupport.initTableInfo();
    }
}
