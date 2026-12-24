package com.bory.gad.resource.category;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-03 批次4A 守卫类单测基类：注册 9 张分类配置表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ResourceCategoryGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initCategoryTables() {
        ResourceCategoryTestSupport.initTableInfo();
    }
}
