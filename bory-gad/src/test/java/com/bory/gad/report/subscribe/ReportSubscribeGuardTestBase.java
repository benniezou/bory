package com.bory.gad.report.subscribe;

import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.report.run.ReportRunTestSupport;
import org.junit.jupiter.api.BeforeAll;

/**
 * GAD-11 批次9B 订阅域守卫单测基类：注册本批 7 张表实体元数据，
 * 并沿用 {@link BaseGuardTestBase} 的静态 OperatorContext mock（默认操作人 2L / user-2）。
 */
public abstract class ReportSubscribeGuardTestBase extends BaseGuardTestBase {

    @BeforeAll
    protected static void initReportSubscribeTables() {
        ReportRunTestSupport.initTableInfo();
    }
}
