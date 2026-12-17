package com.bory.gad.dorm.residence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.base.DormBaseTestSupport;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.domain.DormApplication;
import com.bory.gad.dorm.residence.domain.DormApplicationReview;
import com.bory.gad.dorm.residence.domain.DormCheckinHandover;
import com.bory.gad.dorm.residence.domain.DormCheckoutApplication;
import com.bory.gad.dorm.residence.domain.DormCheckoutItem;
import com.bory.gad.dorm.residence.domain.DormResidentHistory;
import com.bory.gad.dorm.residence.domain.DormTransfer;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6B 单测共用：注册 6A 的 8 张基础/历史表实体 + 6B 的 8 张住宿业务表实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class DormResidenceTestSupport {

    private DormResidenceTestSupport() {
    }

    public static void initTableInfo() {
        DormBaseTestSupport.initTableInfo();
        register(DormApplication.class);
        register(DormApplicationReview.class);
        register(DormAllocation.class);
        register(DormResidentHistory.class);
        register(DormCheckinHandover.class);
        register(DormTransfer.class);
        register(DormCheckoutApplication.class);
        register(DormCheckoutItem.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-residence-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
