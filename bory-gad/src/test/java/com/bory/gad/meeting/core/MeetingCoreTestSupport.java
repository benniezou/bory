package com.bory.gad.meeting.core;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.meeting.core.domain.MeetingAttendee;
import com.bory.gad.meeting.core.domain.MeetingAttendeeHistory;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.core.domain.MeetingNotification;
import com.bory.gad.meeting.core.domain.MeetingRoomRel;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-04 批次5C 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 5 张会议基础信息/会议室关联/参会人员/通知/参会历史表实体元数据。
 */
public final class MeetingCoreTestSupport {

    private MeetingCoreTestSupport() {
    }

    public static void initTableInfo() {
        register(MeetingInfo.class);
        register(MeetingRoomRel.class);
        register(MeetingAttendee.class);
        register(MeetingNotification.class);
        register(MeetingAttendeeHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("meeting-core-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
