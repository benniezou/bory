package com.bory.gad.meeting.room;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-04 批次5A 守卫类单测基类：注册 9 张会议室档案与配置表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class MeetingRoomGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMeetingRoomTables() {
        MeetingRoomTestSupport.initTableInfo();
    }
}
