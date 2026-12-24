package com.bory.gad.meeting.booking;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-04 批次5B 守卫类单测基类：注册 7 张会议预约/申请/安排/审核历史表与 5A 会议室相关实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class MeetingBookingGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initMeetingBookingTables() {
        MeetingBookingTestSupport.initTableInfo();
    }
}
