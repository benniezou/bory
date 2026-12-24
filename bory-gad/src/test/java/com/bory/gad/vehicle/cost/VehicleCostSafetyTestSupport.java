package com.bory.gad.vehicle.cost;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.vehicle.cost.domain.VehicleExpense;
import com.bory.gad.vehicle.cost.domain.VehicleExpenseSyncLog;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenance;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenanceLine;
import com.bory.gad.vehicle.history.domain.VehicleBusinessHistory;
import com.bory.gad.vehicle.safety.domain.ForkliftOperationRecord;
import com.bory.gad.vehicle.safety.domain.VehicleAccident;
import com.bory.gad.vehicle.safety.domain.VehicleException;
import com.bory.gad.vehicle.safety.domain.VehicleViolation;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-08 批次3C（成本/安全/历史）单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 9 张新表的实体元数据。
 */
public final class VehicleCostSafetyTestSupport {

    private VehicleCostSafetyTestSupport() {
    }

    public static void initTableInfo() {
        register(VehicleMaintenance.class);
        register(VehicleMaintenanceLine.class);
        register(VehicleExpense.class);
        register(VehicleExpenseSyncLog.class);
        register(VehicleViolation.class);
        register(VehicleAccident.class);
        register(VehicleException.class);
        register(ForkliftOperationRecord.class);
        register(VehicleBusinessHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("vehicle-cost-safety-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
