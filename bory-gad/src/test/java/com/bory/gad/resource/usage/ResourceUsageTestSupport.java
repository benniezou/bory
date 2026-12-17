package com.bory.gad.resource.usage;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.resource.allocation.domain.ResourceAllocation;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.usage.domain.ResourceBooking;
import com.bory.gad.resource.usage.domain.ResourceException;
import com.bory.gad.resource.usage.domain.ResourceInspection;
import com.bory.gad.resource.usage.domain.ResourceLoan;
import com.bory.gad.resource.usage.domain.ResourceLoanLine;
import com.bory.gad.resource.usage.domain.ResourceMaintenance;
import com.bory.gad.resource.usage.domain.ResourceMaintenanceLine;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-03 批次4D 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 7 张使用表及 4B 档案、4C1 分配关系实体元数据。
 */
public final class ResourceUsageTestSupport {

    private ResourceUsageTestSupport() {
    }

    public static void initTableInfo() {
        register(ResourceBooking.class);
        register(ResourceLoan.class);
        register(ResourceLoanLine.class);
        register(ResourceMaintenance.class);
        register(ResourceMaintenanceLine.class);
        register(ResourceInspection.class);
        register(ResourceException.class);
        register(ResourceArchive.class);
        register(ResourceAllocation.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("resource-usage-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
