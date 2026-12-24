package com.bory.gad.resource.exchange;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-03 批次4C2 守卫类单测基类：注册导入导出/查询方案及复用档案/分类表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ResourceExchangeGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initExchangeTables() {
        ResourceExchangeTestSupport.initTableInfo();
    }
}
