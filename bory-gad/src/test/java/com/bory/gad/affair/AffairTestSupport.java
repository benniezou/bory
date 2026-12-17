package com.bory.gad.affair;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.affair.catalog.domain.ServiceCategory;
import com.bory.gad.affair.catalog.domain.ServiceItem;
import com.bory.gad.affair.catalog.domain.ServiceItemRequirement;
import com.bory.gad.affair.lostfound.domain.LostFoundClaim;
import com.bory.gad.affair.lostfound.domain.LostFoundRecord;
import com.bory.gad.affair.service.domain.ServiceEvaluation;
import com.bory.gad.affair.service.domain.ServiceHandlingRecord;
import com.bory.gad.affair.service.domain.ServiceRequest;
import com.bory.gad.affair.service.domain.ServiceRequestLine;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-09 批次2A 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 9 张表的实体元数据。
 */
public final class AffairTestSupport {

    private AffairTestSupport() {
    }

    public static void initTableInfo() {
        register(ServiceCategory.class);
        register(ServiceItem.class);
        register(ServiceItemRequirement.class);
        register(ServiceRequest.class);
        register(ServiceRequestLine.class);
        register(ServiceHandlingRecord.class);
        register(ServiceEvaluation.class);
        register(LostFoundRecord.class);
        register(LostFoundClaim.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("affair-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
