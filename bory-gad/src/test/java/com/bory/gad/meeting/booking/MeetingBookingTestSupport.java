package com.bory.gad.meeting.booking;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.meeting.booking.domain.MeetingApplication;
import com.bory.gad.meeting.booking.domain.MeetingApplicationRoom;
import com.bory.gad.meeting.booking.domain.MeetingArrangement;
import com.bory.gad.meeting.booking.domain.MeetingArrangementRoom;
import com.bory.gad.meeting.booking.domain.MeetingBooking;
import com.bory.gad.meeting.booking.domain.MeetingBookingRoom;
import com.bory.gad.meeting.booking.domain.MeetingReviewHistory;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-04 批次5B 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 7 张会议预约/申请/安排/审核历史表以及
 * 5A 会议室档案/布局/开放时段/特殊日历的实体元数据。
 */
public final class MeetingBookingTestSupport {

    private MeetingBookingTestSupport() {
    }

    public static void initTableInfo() {
        register(MeetingBooking.class);
        register(MeetingBookingRoom.class);
        register(MeetingApplication.class);
        register(MeetingApplicationRoom.class);
        register(MeetingArrangement.class);
        register(MeetingArrangementRoom.class);
        register(MeetingReviewHistory.class);
        register(MeetingRoom.class);
        register(MeetingRoomLayout.class);
        register(MeetingRoomOpening.class);
        register(MeetingRoomCalendar.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("meeting-booking-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
