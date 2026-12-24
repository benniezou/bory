package com.bory.gad.dorm.daily;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.daily.domain.DormCommonAreaUsage;
import com.bory.gad.dorm.daily.domain.DormException;
import com.bory.gad.dorm.daily.domain.DormStatisticsSnapshot;
import com.bory.gad.dorm.daily.domain.DormVisitor;
import com.bory.gad.dorm.fee.DormFeeTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6E 日常管理单测共用：注册 6A 基础/历史表 + 6B 住宿业务表（含 DormAllocation）
 * + 6D 收费表（含 DormBill）+ 6E 日常 4 张表实体元数据，供 Lambda 条件构造器解析列名。
 */
public final class DormDailyTestSupport {

    private DormDailyTestSupport() {
    }

    public static void initTableInfo() {
        DormFeeTestSupport.initTableInfo();
        register(DormVisitor.class);
        register(DormCommonAreaUsage.class);
        register(DormException.class);
        register(DormStatisticsSnapshot.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-daily-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
