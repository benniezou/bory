package com.bory.gad.vehicle.operation;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleApplicationReview;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.domain.VehicleEnergyRecord;
import com.bory.gad.vehicle.operation.domain.VehicleMeterRecord;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.domain.VehicleTrip;
import com.bory.gad.vehicle.operation.domain.VehicleTripStop;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-08 车辆运营单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 8 张运营表的实体元数据。
 */
public final class VehicleOperationTestSupport {

    private VehicleOperationTestSupport() {
    }

    public static void initTableInfo() {
        register(VehicleApplication.class);
        register(VehicleApplicationReview.class);
        register(VehicleDispatch.class);
        register(VehicleTask.class);
        register(VehicleTrip.class);
        register(VehicleTripStop.class);
        register(VehicleMeterRecord.class);
        register(VehicleEnergyRecord.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("vehicle-operation-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
