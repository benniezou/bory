package com.bory.gad.base;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.base.audit.domain.GadOperationAudit;
import com.bory.gad.base.config.domain.ServiceConfig;
import com.bory.gad.base.config.domain.ServiceConfigHistory;
import com.bory.gad.base.contract.domain.Contract;
import com.bory.gad.base.contract.domain.ContractVersion;
import com.bory.gad.base.file.domain.GadFileRelation;
import com.bory.gad.base.role.domain.GadRole;
import com.bory.gad.base.role.domain.GadRoleDataScope;
import com.bory.gad.base.role.domain.GadRolePermission;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-01 基础域单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册实体元数据。
 */
public final class BaseTestSupport {

    private BaseTestSupport() {
    }

    public static void initTableInfo() {
        register(Contract.class);
        register(ContractVersion.class);
        register(ServiceConfig.class);
        register(ServiceConfigHistory.class);
        register(GadRole.class);
        register(GadRolePermission.class);
        register(GadRoleDataScope.class);
        register(GadFileRelation.class);
        register(GadOperationAudit.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("base-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
