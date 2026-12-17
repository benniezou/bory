package com.bory.gad.meeting.execution;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.meeting.core.domain.MeetingInfo;
import com.bory.gad.meeting.execution.domain.MeetingException;
import com.bory.gad.meeting.execution.domain.MeetingExecutionLog;
import com.bory.gad.meeting.execution.domain.MeetingServiceExecution;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequest;
import com.bory.gad.meeting.execution.domain.MeetingServiceRequestLine;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-04 批次5D 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 5 张服务/执行/日志/异常表实体元数据，
 * 以及联动 5C 正式会议主档（MeetingInfo，供 MeetingExecutionLogTxService 的 lambdaUpdate CAS 与
 * MeetingServiceRequest/Exception 的正式会议校验使用）。
 */
public final class MeetingExecutionTestSupport {

    private MeetingExecutionTestSupport() {
    }

    public static void initTableInfo() {
        register(MeetingServiceRequest.class);
        register(MeetingServiceRequestLine.class);
        register(MeetingServiceExecution.class);
        register(MeetingExecutionLog.class);
        register(MeetingException.class);
        register(MeetingInfo.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("meeting-execution-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
