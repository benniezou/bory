package com.bory.gad.dorm.base;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.domain.DormBusinessHistory;
import com.bory.gad.dorm.base.domain.DormFacility;
import com.bory.gad.dorm.base.domain.DormFloor;
import com.bory.gad.dorm.base.domain.DormMasterHistory;
import com.bory.gad.dorm.base.domain.DormRoom;
import com.bory.gad.dorm.base.domain.DormType;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-06 批次6A 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 8 张宿舍基础档案与历史表的实体元数据。
 */
public final class DormBaseTestSupport {

    private DormBaseTestSupport() {
    }

    public static void initTableInfo() {
        register(DormType.class);
        register(DormBuilding.class);
        register(DormFloor.class);
        register(DormRoom.class);
        register(DormBed.class);
        register(DormFacility.class);
        register(DormMasterHistory.class);
        register(DormBusinessHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("dorm-base-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
