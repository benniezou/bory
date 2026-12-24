package com.bory.gad.vehicle.archive;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.vehicle.archive.domain.DriverQualification;
import com.bory.gad.vehicle.archive.domain.VehicleCheckRecord;
import com.bory.gad.vehicle.archive.domain.VehicleContract;
import com.bory.gad.vehicle.archive.domain.VehicleDocument;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.domain.VehicleInspection;
import com.bory.gad.vehicle.archive.domain.VehicleInsurance;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-08 车辆档案单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 7 张表的实体元数据。
 */
public final class VehicleArchiveTestSupport {

    private VehicleArchiveTestSupport() {
    }

    public static void initTableInfo() {
        register(VehicleContract.class);
        register(VehicleDriver.class);
        register(DriverQualification.class);
        register(VehicleDocument.class);
        register(VehicleInsurance.class);
        register(VehicleInspection.class);
        register(VehicleCheckRecord.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("vehicle-archive-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
