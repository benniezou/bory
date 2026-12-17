package com.bory.gad.meeting.minutes;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-04 批次5E 守卫类单测基类：注册 5E 7 张表 + 5C 正式会议 + 5D 服务申请/明细实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class MinutesGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMinutesTables() {
        MinutesTestSupport.initTableInfo();
    }
}
