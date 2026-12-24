package com.bory.gad.meeting.minutes;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseSyncLog;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import com.bory.gad.meeting.minutes.domain.MeetingMinutesVersion;
import com.bory.gad.meeting.minutes.domain.MeetingResolution;
import com.bory.gad.meeting.minutes.domain.MeetingResolutionTracking;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-04 批次5E 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测无 Mapper 扫描，需手动注册 5E 7 张表实体元数据，
 * 以及联动 5C 正式会议主档（MeetingInfo）与 5D 会议服务申请/明细（来源服务明细只读校验）。
 */
public final class MinutesTestSupport {

    private MinutesTestSupport() {
    }

    public static void initTableInfo() {
        register(MeetingMinutes.class);
        register(MeetingMinutesVersion.class);
        register(MeetingResolution.class);
        register(MeetingResolutionTracking.class);
        register(MeetingExpense.class);
        register(MeetingExpenseLine.class);
        register(MeetingExpenseSyncLog.class);
        register(MeetingInfo.class);
        register(MeetingServiceRequest.class);
        register(MeetingServiceRequestLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("meeting-minutes-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
