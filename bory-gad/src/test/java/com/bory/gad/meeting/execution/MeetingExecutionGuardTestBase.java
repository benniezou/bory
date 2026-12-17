package com.bory.gad.meeting.execution;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-04 批次5D 守卫类单测基类：注册 5 张会议服务与执行表 + 5C 正式会议表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class MeetingExecutionGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMeetingExecutionTables() {
        MeetingExecutionTestSupport.initTableInfo();
    }
}
