package com.bory.gad.dorm.fee;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-06 批次6D 收费与费用归集守卫类单测基类：注册 6A + 6B 住宿（含 DormAllocation）+ 6D 收费表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class DormFeeGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initDormFeeTables() {
        DormFeeTestSupport.initTableInfo();
    }
}
