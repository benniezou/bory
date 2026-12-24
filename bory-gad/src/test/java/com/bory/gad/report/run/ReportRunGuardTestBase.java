package com.bory.gad.report.run;

import com.bory.gad.base.BaseGuardTestBase;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-11 批次9B 运行域守卫单测基类：注册本批 7 张表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ReportRunGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initReportRunTables() {
        ReportRunTestSupport.initTableInfo();
    }
}
