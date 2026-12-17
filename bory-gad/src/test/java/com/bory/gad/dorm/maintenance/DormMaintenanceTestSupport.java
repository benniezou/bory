package com.bory.gad.dorm.maintenance;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.base.DormBaseTestSupport;
import com.bory.gad.dorm.maintenance.domain.DormMaintenance;
import com.bory.gad.dorm.maintenance.domain.DormMaintenanceLine;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6C 维修域单测共用：注册 6A 的 8 张基础/历史表实体 + 维修单、维修费用明细 2 张表实体元数据，
 * 供 Lambda 条件构造器解析列名（单测无 Mapper 扫描）。
 */
public final class DormMaintenanceTestSupport {

    private DormMaintenanceTestSupport() {
    }

    public static void initTableInfo() {
        DormBaseTestSupport.initTableInfo();
        register(DormMaintenance.class);
        register(DormMaintenanceLine.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-maintenance-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
