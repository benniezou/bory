package com.bory.gad.dorm.fee;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormExpenseSyncLog;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
import com.bory.gad.dorm.residence.DormResidenceTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6D 收费与费用归集单测共用：注册 6A 的 8 张基础/历史表 + 6B 的 8 张住宿业务表（含 DormAllocation）
 * + 6D 的 4 张收费/归集表实体元数据，供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class DormFeeTestSupport {

    private DormFeeTestSupport() {
    }

    public static void initTableInfo() {
        DormResidenceTestSupport.initTableInfo();
        register(DormFeeRule.class);
        register(DormBill.class);
        register(DormBillLine.class);
        register(DormExpenseSyncLog.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-fee-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
