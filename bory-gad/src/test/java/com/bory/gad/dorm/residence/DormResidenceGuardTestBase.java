package com.bory.gad.dorm.residence;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-06 批次6B 守卫类单测基类：注册 6A/6B 共 16 张表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class DormResidenceGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initDormResidenceTables() {
        DormResidenceTestSupport.initTableInfo();
    }
}
