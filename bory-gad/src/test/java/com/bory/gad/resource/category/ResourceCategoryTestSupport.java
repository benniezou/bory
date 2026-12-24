package com.bory.gad.resource.category;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.gad.resource.category.domain.ResourceAttributeField;
import com.bory.gad.resource.category.domain.ResourceAttributeTemplate;
import com.bory.gad.resource.category.domain.ResourceCategory;
import com.bory.gad.resource.category.domain.ResourceCategoryAttribute;
import com.bory.gad.resource.category.domain.ResourceCategoryLifecycle;
import com.bory.gad.resource.category.domain.ResourceCategoryRule;
import com.bory.gad.resource.category.domain.ResourceCategoryRuleHistory;
import com.bory.gad.resource.category.domain.ResourceCategoryTemplate;
import com.bory.gad.resource.category.domain.ResourceCategoryVersion;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * GAD-03 批次4A 单测共用：Lambda 条件构造器解析列名依赖 TableInfo 缓存，
 * 单测没有 Mapper 扫描，需手动注册 9 张配置表的实体元数据。
 */
public final class ResourceCategoryTestSupport {

    private ResourceCategoryTestSupport() {
    }

    public static void initTableInfo() {
        register(ResourceCategory.class);
        register(ResourceCategoryVersion.class);
        register(ResourceAttributeTemplate.class);
        register(ResourceAttributeField.class);
        register(ResourceCategoryTemplate.class);
        register(ResourceCategoryAttribute.class);
        register(ResourceCategoryRule.class);
        register(ResourceCategoryRuleHistory.class);
        register(ResourceCategoryLifecycle.class);
    }

    private static void register(Class<?> entityClass) {
        if (TableInfoHelper.getTableInfo(entityClass) != null) {
            return;
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace("resource-category-test");
        TableInfoHelper.initTableInfo(assistant, entityClass);
    }
}
