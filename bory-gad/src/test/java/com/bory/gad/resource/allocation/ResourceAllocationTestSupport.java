package com.bory.gad.resource.allocation;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplication;
import com.bory.gad.resource.allocation.domain.ResourceAllocationApplicationLine;
import com.bory.gad.resource.allocation.domain.ResourceAllocationDepartment;
import com.bory.gad.resource.allocation.domain.ResourceAllocationHistory;
import com.bory.gad.resource.allocation.domain.ResourceHandover;
import com.bory.gad.resource.allocation.domain.ResourceHandoverLine;
import com.bory.gad.resource.allocation.domain.ResourceRecovery;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.domain.ResourceLocationHistory;
import com.bory.gad.resource.archive.domain.ResourceOwnership;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-03 批次4C1 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 8 张分配/交接/回收/历史表及 4B 档案/归属/地点历史实体元数据。
 */
public final class ResourceAllocationTestSupport {

    private ResourceAllocationTestSupport() {
    }

    public static void initTableInfo() {
        register(ResourceAllocationApplication.class);
        register(ResourceAllocationApplicationLine.class);
        register(ResourceAllocation.class);
        register(ResourceAllocationDepartment.class);
        register(ResourceHandover.class);
        register(ResourceHandoverLine.class);
        register(ResourceRecovery.class);
        register(ResourceAllocationHistory.class);
        register(ResourceArchive.class);
        register(ResourceOwnership.class);
        register(ResourceLocationHistory.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("resource-allocation-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
