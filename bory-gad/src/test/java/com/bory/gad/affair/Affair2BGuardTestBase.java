package com.bory.gad.affair;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-09 批次2B 守卫类单测基类：注册 12 张 2B 表实体元数据，并沿用 {@link BaseGuardTestBase}
 * 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class Affair2BGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void init2BTables() {
        Affair2BTestSupport.initTableInfo();
    }
}
