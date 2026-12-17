package com.bory.gad.meeting.core;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-04 批次5C 守卫类单测基类：注册 5 张会议核心表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class MeetingCoreGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMeetingCoreTables() {
        MeetingCoreTestSupport.initTableInfo();
    }
}
