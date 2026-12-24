package com.bory.gad.dorm.daily;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-06 批次6E 日常管理守卫类单测基类：注册 6A + 6B + 6D + 6E 表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class DormDailyGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initDormDailyTables() {
        DormDailyTestSupport.initTableInfo();
    }
}
