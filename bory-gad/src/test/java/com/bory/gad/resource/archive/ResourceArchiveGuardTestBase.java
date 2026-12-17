package com.bory.gad.resource.archive;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-03 批次4B 守卫类单测基类：注册 10 张档案/批次/转换表实体元数据，并沿用
 * {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ResourceArchiveGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initArchiveTables() {
        ResourceArchiveTestSupport.initTableInfo();
    }
}
