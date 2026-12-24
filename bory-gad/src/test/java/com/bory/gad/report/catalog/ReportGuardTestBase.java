package com.bory.gad.report.catalog;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-11 批次9A 报表目录守卫类单测基类：注册 6 张报表目录表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ReportGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initReportCatalogTables() {
        ReportCatalogTestSupport.initTableInfo();
    }
}
