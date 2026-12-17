package com.bory.gad.meeting.room;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.meeting.room.domain.MeetingRoom;
import com.bory.gad.meeting.room.domain.MeetingRoomCalendar;
import com.bory.gad.meeting.room.domain.MeetingRoomCategory;
import com.bory.gad.meeting.room.domain.MeetingRoomCategoryRel;
import com.bory.gad.meeting.room.domain.MeetingRoomLayout;
import com.bory.gad.meeting.room.domain.MeetingRoomOpening;
import com.bory.gad.meeting.room.domain.MeetingRoomResource;
import com.bory.gad.meeting.room.domain.MeetingRoomStatusHistory;
import com.bory.gad.meeting.room.domain.MeetingRoomVersion;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-04 批次5A 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 9 张会议室档案与配置表的实体元数据。
 */
public final class MeetingRoomTestSupport {

    private MeetingRoomTestSupport() {
    }

    public static void initTableInfo() {
        register(MeetingRoom.class);
        register(MeetingRoomCategory.class);
        register(MeetingRoomCategoryRel.class);
        register(MeetingRoomLayout.class);
        register(MeetingRoomResource.class);
        register(MeetingRoomOpening.class);
        register(MeetingRoomCalendar.class);
        register(MeetingRoomStatusHistory.class);
        register(MeetingRoomVersion.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("meeting-room-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
