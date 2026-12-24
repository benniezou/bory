package com.bory.gad.dorm.base;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-06 批次6A 守卫类单测基类：注册 8 张宿舍基础档案与历史表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class DormBaseGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initDormTables() {
        DormBaseTestSupport.initTableInfo();
    }
}
